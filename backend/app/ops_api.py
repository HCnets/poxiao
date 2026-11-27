"""D4 教师任务 / 学情预警 / 班级排行 / 学生详情 / 动态流路由。

只读取 ``study_events`` 的每日汇总计数与任务成员关系，不接收笔记、题目原文。
所有入口先做班级归属校验；教师看自己创建的班，学生看自己加入的班。
"""
from __future__ import annotations

import sqlite3
from datetime import date, datetime, timedelta

from fastapi import APIRouter, Depends, HTTPException, Query, status

from .api import _audit, _owned_class
from .classroom_api import _member_class
from .db import get_conn
from .ops_schemas import (
    FeedItemOut,
    FeedOut,
    RankingMemberOut,
    RankingOut,
    RecentSubmissionOut,
    StudentActivityOut,
    StudentDetailOut,
    StudentWeakPointOut,
    TaskCreateIn,
    TaskListOut,
    TaskOut,
    TeacherDashboardOut,
    TrendPointOut,
    WarningActionIn,
    WarningActionResultOut,
    WarningBatchIn,
    WarningListOut,
    WarningStudentOut,
)
from .security import CurrentUser, iso_utc, require_student, require_teacher

router = APIRouter(prefix="/api")

TASK_PRIVACY_NOTE = "只展示任务完成计数，不展示答题原文。"
FEED_PRIVACY_NOTE = "动态只展示每日学习计数，不展示笔记或题目内容。"


# ---------------------------------------------------------------------------
# 基础辅助
# ---------------------------------------------------------------------------


def _class_for_user(conn: sqlite3.Connection, user: dict, class_id: int) -> sqlite3.Row:
    if user["role"] == "teacher":
        return _owned_class(conn, user, class_id)
    return _member_class(conn, user, class_id)


def _today() -> date:
    return date.today()


def _week_start(day: date | None = None) -> date:
    day = day or _today()
    return day - timedelta(days=day.weekday())


def _date_label(raw: str | None) -> str:
    if not raw:
        return "暂无"
    try:
        day = date.fromisoformat(raw[:10])
    except ValueError:
        return raw
    today = _today()
    if day == today:
        return "今天"
    if day == today - timedelta(days=1):
        return "昨天"
    return f"{day.month}月{day.day}日"


def _member_count(conn: sqlite3.Connection, class_id: int) -> int:
    return conn.execute(
        "SELECT COUNT(*) FROM class_members WHERE class_id = ?", (class_id,)
    ).fetchone()[0]


def _task_rules(task_type: str, target_value: int, target_unit: str, points: int) -> list[str]:
    unit = "道真题" if target_unit == "questions" else "分钟"
    if task_type == "practice":
        return [
            f"本周内完成 {target_value} {unit}，题目来源为课程题库。",
            f"统计个人完成数量，按完成情况获得 {points} 班级积分。",
            "严禁抄袭，诚信参与，系统将自动记录答题数据。",
        ]
    if task_type == "wrong":
        return [
            f"本周内完成 {target_value} {unit}错题回炉。",
            f"按回炉完成情况获得 {points} 班级积分。",
            "只统计已订正题目，未订正不计入进度。",
        ]
    if task_type == "focus":
        return [
            f"本周内累计专注 {target_value} {unit}。",
            f"按专注时长获得 {points} 班级积分。",
            "离开专注页面的时间不计入。",
        ]
    return [
        f"完成老师布置的 {target_value} {unit}自定义任务。",
        f"完成后获得 {points} 班级积分。",
        "任务完成情况以系统记录为准。",
    ]


def _task_done(conn: sqlite3.Connection, task: sqlite3.Row, student_id: int | None = None) -> int:
    column = "cards_reviewed" if task["target_unit"] == "questions" else "minutes"
    params: list[object] = [task["class_id"], task["id"]]
    student_filter = ""
    if student_id is not None:
        student_filter = " AND e.student_id = ?"
        params.append(student_id)
    row = conn.execute(
        f"""
        SELECT COALESCE(SUM(e.{column}), 0) AS done
        FROM class_task_members m
        JOIN study_events e ON e.class_id = ? AND e.student_id = m.student_id
        WHERE m.task_id = ?
          AND e.event_date >= date(?) AND e.event_date <= ?
          {student_filter}
        """,
        (task["class_id"], task["id"], task["created_at"], task["deadline"], *params[2:]),
    ).fetchone()
    return int(row["done"] if row else 0)


def _task_out(conn: sqlite3.Connection, task: sqlite3.Row, user: dict) -> TaskOut:
    class_id = task["class_id"]
    total_count = _member_count(conn, class_id)
    joined_count = conn.execute(
        "SELECT COUNT(*) FROM class_task_members WHERE task_id = ?", (task["id"],)
    ).fetchone()[0]
    joined = conn.execute(
        "SELECT 1 FROM class_task_members WHERE task_id = ? AND student_id = ?",
        (task["id"], user["id"]),
    ).fetchone() is not None if user["role"] == "student" else True
    my_done = _task_done(conn, task, user["id"] if user["role"] == "student" else None)
    overall_total = task["target_value"] * joined_count
    overall_done = min(overall_total, _task_done(conn, task))
    my_total = task["target_value"]
    my_done = min(my_total, my_done)
    deadline = date.fromisoformat(task["deadline"])
    return TaskOut(
        id=task["id"],
        class_id=class_id,
        title=task["title"],
        description=task["description"],
        task_type=task["task_type"],
        target_value=task["target_value"],
        target_unit=task["target_unit"],
        deadline=deadline,
        status=task["status"],
        points=task["points"],
        joined_count=joined_count,
        total_count=total_count,
        overall_done=overall_done,
        overall_total=overall_total,
        my_done=my_done,
        my_total=my_total,
        joined=joined,
        days_left=max(0, (deadline - _today()).days),
        rules=_task_rules(task["task_type"], task["target_value"], task["target_unit"], task["points"]),
    )


def _class_row(conn: sqlite3.Connection, class_id: int) -> sqlite3.Row:
    row = conn.execute(
        """
        SELECT c.*, t.name AS tenant_name, u.display_name AS teacher_name
        FROM classes c
        JOIN tenants t ON t.id = c.tenant_id
        JOIN users u ON u.id = c.teacher_id
        WHERE c.id = ?
        """,
        (class_id,),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="班级不存在")
    return row


# ---------------------------------------------------------------------------
# 任务
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/tasks", response_model=TaskListOut)
def list_tasks(
    class_id: int,
    user: CurrentUser,
    conn: sqlite3.Connection = Depends(get_conn),
) -> TaskListOut:
    _class_for_user(conn, user, class_id)
    rows = conn.execute(
        """
        SELECT * FROM class_tasks
        WHERE class_id = ? AND tenant_id = ?
        ORDER BY CASE status WHEN 'active' THEN 0 ELSE 1 END, deadline ASC, id DESC
        """,
        (class_id, user["tenant_id"]),
    ).fetchall()
    return TaskListOut(
        class_id=class_id,
        tasks=[_task_out(conn, row, user) for row in rows],
        privacy_note=TASK_PRIVACY_NOTE,
    )


@router.post("/classes/{class_id}/tasks", response_model=TaskOut, status_code=201)
def create_task(
    class_id: int,
    payload: TaskCreateIn,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> TaskOut:
    cls = _owned_class(conn, user, class_id)
    if payload.deadline < _today():
        raise HTTPException(status_code=422, detail="截止时间不能早于今天")

    student_ids: list[int]
    if payload.audience == "selected":
        if not payload.student_ids:
            raise HTTPException(status_code=422, detail="按学生发布时至少选择一位学生")
        placeholders = ",".join("?" for _ in payload.student_ids)
        rows = conn.execute(
            f"""
            SELECT student_id FROM class_members
            WHERE class_id = ? AND student_id IN ({placeholders})
            """,
            (class_id, *payload.student_ids),
        ).fetchall()
        student_ids = [row["student_id"] for row in rows]
        if len(student_ids) != len(set(payload.student_ids)):
            raise HTTPException(status_code=422, detail="包含不属于本班的学生")
    else:
        student_ids = [
            row["student_id"]
            for row in conn.execute(
                "SELECT student_id FROM class_members WHERE class_id = ?", (class_id,)
            ).fetchall()
        ]

    with conn:
        task_id = conn.execute(
            """
            INSERT INTO class_tasks
                (tenant_id, class_id, teacher_id, title, description, task_type,
                 target_value, target_unit, deadline, points, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'active')
            """,
            (
                cls["tenant_id"], class_id, user["id"], payload.title,
                payload.description, payload.task_type, payload.target_value,
                payload.target_unit, payload.deadline.isoformat(), payload.points,
            ),
        ).lastrowid
        for student_id in student_ids:
            conn.execute(
                """
                INSERT OR IGNORE INTO class_task_members (task_id, student_id, tenant_id)
                VALUES (?, ?, ?)
                """,
                (task_id, student_id, cls["tenant_id"]),
            )
        _audit(conn, cls["tenant_id"], user["id"], "task.create",
               f"class_id={class_id}, task_id={task_id}, members={len(student_ids)}")
    row = conn.execute("SELECT * FROM class_tasks WHERE id = ?", (task_id,)).fetchone()
    return _task_out(conn, row, user)


@router.post("/classes/{class_id}/tasks/{task_id}/join", response_model=TaskOut)
def join_task(
    class_id: int,
    task_id: int,
    user: dict = Depends(require_student),
    conn: sqlite3.Connection = Depends(get_conn),
) -> TaskOut:
    cls = _member_class(conn, user, class_id)
    task = conn.execute(
        "SELECT * FROM class_tasks WHERE id = ? AND class_id = ? AND tenant_id = ?",
        (task_id, class_id, cls["tenant_id"]),
    ).fetchone()
    if task is None:
        raise HTTPException(status_code=404, detail="任务不存在")
    if task["status"] != "active":
        raise HTTPException(status_code=409, detail="任务已结束")
    with conn:
        conn.execute(
            """
            INSERT OR IGNORE INTO class_task_members (task_id, student_id, tenant_id)
            VALUES (?, ?, ?)
            """,
            (task_id, user["id"], cls["tenant_id"]),
        )
        _audit(conn, cls["tenant_id"], user["id"], "task.join",
               f"class_id={class_id}, task_id={task_id}")
    return _task_out(conn, task, user)


@router.post("/classes/{class_id}/tasks/{task_id}/leave", response_model=TaskOut)
def leave_task(
    class_id: int,
    task_id: int,
    user: dict = Depends(require_student),
    conn: sqlite3.Connection = Depends(get_conn),
) -> TaskOut:
    cls = _member_class(conn, user, class_id)
    task = conn.execute(
        "SELECT * FROM class_tasks WHERE id = ? AND class_id = ? AND tenant_id = ?",
        (task_id, class_id, cls["tenant_id"]),
    ).fetchone()
    if task is None:
        raise HTTPException(status_code=404, detail="任务不存在")
    with conn:
        conn.execute(
            "DELETE FROM class_task_members WHERE task_id = ? AND student_id = ?",
            (task_id, user["id"]),
        )
        _audit(conn, cls["tenant_id"], user["id"], "task.leave",
               f"class_id={class_id}, task_id={task_id}")
    return _task_out(conn, task, user)


# ---------------------------------------------------------------------------
# 排行
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/ranking", response_model=RankingOut)
def ranking(
    class_id: int,
    user: CurrentUser,
    range: str = Query("week", pattern="^(week|all)$"),
    conn: sqlite3.Connection = Depends(get_conn),
) -> RankingOut:
    cls = _class_for_user(conn, user, class_id)
    if range == "week":
        start = _week_start().isoformat()
        end = (_week_start() + timedelta(days=6)).isoformat()
        extra = " AND e.event_date BETWEEN ? AND ?"
        params: tuple[object, ...] = (start, end)
    else:
        extra = ""
        params = ()
    rows = conn.execute(
        f"""
        SELECT u.id AS student_id, u.display_name,
               COALESCE(SUM(e.minutes), 0) AS minutes,
               COUNT(DISTINCT e.event_date) AS active_days
        FROM class_members m
        JOIN users u ON u.id = m.student_id
        LEFT JOIN study_events e
               ON e.class_id = m.class_id AND e.student_id = m.student_id
               AND e.tenant_id = ? {extra}
        WHERE m.class_id = ?
        GROUP BY u.id, u.display_name
        ORDER BY minutes DESC, u.display_name ASC
        """,
        (cls["tenant_id"], *params, class_id),
    ).fetchall()
    members: list[RankingMemberOut] = []
    my_rank = 0
    for index, row in enumerate(rows, start=1):
        active_days = int(row["active_days"])
        completion = min(100, round(active_days * 100 / (5 if range == "week" else 20)))
        is_me = int(row["student_id"]) == int(user["id"])
        if is_me:
            my_rank = index
        members.append(
            RankingMemberOut(
                student_id=int(row["student_id"]),
                display_name=row["display_name"],
                minutes=int(row["minutes"]),
                completion_percent=completion,
                is_me=is_me,
            )
        )
    return RankingOut(
        class_id=class_id,
        range=range,
        member_count=_member_count(conn, class_id),
        my_rank=my_rank,
        members=members,
        updated_at=iso_utc(),
    )


# ---------------------------------------------------------------------------
# 学情预警
# ---------------------------------------------------------------------------


def _warning_rows(conn: sqlite3.Connection, cls: sqlite3.Row) -> list[WarningStudentOut]:
    week_start = _week_start()
    rows = conn.execute(
        """
        SELECT u.id AS student_id, u.display_name,
               COALESCE(SUM(e.minutes), 0) AS minutes,
               COALESCE(SUM(e.cards_reviewed), 0) AS cards,
               COALESCE(SUM(e.correct_count), 0) AS correct,
               COALESCE(SUM(CASE WHEN e.event_date >= ? THEN e.minutes ELSE 0 END), 0) AS week_minutes,
               COALESCE(SUM(CASE WHEN e.event_date >= ? THEN e.cards_reviewed ELSE 0 END), 0) AS week_cards,
               COALESCE(SUM(CASE WHEN e.event_date >= ? THEN e.correct_count ELSE 0 END), 0) AS week_correct,
               COUNT(DISTINCT CASE WHEN e.event_date >= ? THEN e.event_date END) AS week_active_days,
               MAX(e.event_date) AS last_active
        FROM class_members m
        JOIN users u ON u.id = m.student_id
        LEFT JOIN study_events e
               ON e.class_id = m.class_id AND e.student_id = m.student_id
               AND e.tenant_id = ?
        WHERE m.class_id = ?
        GROUP BY u.id, u.display_name
        ORDER BY u.display_name ASC
        """,
        (week_start.isoformat(), week_start.isoformat(), week_start.isoformat(),
         week_start.isoformat(), cls["tenant_id"], cls["id"]),
    ).fetchall()
    actions = {
        int(row["student_id"]): row["status"]
        for row in conn.execute(
            "SELECT student_id, status FROM class_warning_actions WHERE class_id = ?",
            (cls["id"],),
        ).fetchall()
    }
    today = _today()
    students: list[WarningStudentOut] = []
    for row in rows:
        week_cards_for_risk = int(row["week_cards"])
        week_correct_for_risk = int(row["week_correct"])
        accuracy = week_correct_for_risk / week_cards_for_risk if week_cards_for_risk > 0 else 0.0
        all_cards = int(row["cards"])
        all_correct = int(row["correct"])
        display_mastery = round(all_correct * 100 / all_cards) if all_cards > 0 else 0
        last_raw = row["last_active"]
        if last_raw:
            try:
                inactive_days = (today - date.fromisoformat(last_raw[:10])).days
            except ValueError:
                inactive_days = 999
        else:
            inactive_days = 999
        if inactive_days >= 3 or (week_cards_for_risk > 0 and accuracy < 0.5):
            risk = "high"
            reason = f"连续 {min(inactive_days, 30)} 天未学习" if inactive_days >= 3 else "错题率上升"
        elif inactive_days >= 2 or (week_cards_for_risk > 0 and accuracy < 0.65):
            risk = "medium"
            reason = f"连续 {min(inactive_days, 30)} 天未学习" if inactive_days >= 2 else "错题率上升"
        else:
            risk = "low"
            reason = "任务逾期" if inactive_days >= 1 else "状态良好"
        default_status = "pending" if risk in ("high", "medium") else "none"
        week_cards = int(row["week_cards"])
        week_correct = int(row["week_correct"])
        student_id = int(row["student_id"])
        detail_rows = conn.execute(
            """
            SELECT event_date, minutes, cards_reviewed FROM study_events
            WHERE class_id = ? AND tenant_id = ? AND student_id = ?
            ORDER BY event_date DESC LIMIT 4
            """,
            (cls["id"], cls["tenant_id"], student_id),
        ).fetchall()
        activities = [
            StudentActivityOut(
                text=f"完成了 {int(event['minutes'])} 分钟学习 · {int(event['cards_reviewed'])} 题",
                time=_date_label(event["event_date"]),
                kind="note" if int(event["cards_reviewed"]) > 0 else "video",
            )
            for event in detail_rows
        ]
        weak_rows = conn.execute(
            """
            SELECT name, mastery FROM student_weak_points
            WHERE class_id = ? AND student_id = ?
            ORDER BY mastery ASC, id ASC LIMIT 5
            """,
            (cls["id"], student_id),
        ).fetchall()
        weak_points = [
            StudentWeakPointOut(name=weak["name"], mastery=int(weak["mastery"]))
            for weak in weak_rows
        ]
        trend_rows = conn.execute(
            """
            SELECT event_date, minutes FROM study_events
            WHERE class_id = ? AND tenant_id = ? AND student_id = ?
              AND event_date >= ?
            """,
            (cls["id"], cls["tenant_id"], student_id, week_start.isoformat()),
        ).fetchall()
        trend_map = {trend["event_date"]: int(trend["minutes"]) for trend in trend_rows}
        trend = [
            TrendPointOut(
                label=f"{(week_start + timedelta(days=offset)).month}/{(week_start + timedelta(days=offset)).day}",
                value=trend_map.get((week_start + timedelta(days=offset)).isoformat(), 0),
            )
            for offset in range(7)
        ]

        def long_trend(days: int) -> list[TrendPointOut]:
            start = today - timedelta(days=days - 1)
            rows = conn.execute(
                """
                SELECT event_date, minutes FROM study_events
                WHERE class_id = ? AND tenant_id = ? AND student_id = ?
                  AND event_date >= ?
                """,
                (cls["id"], cls["tenant_id"], student_id, start.isoformat()),
            ).fetchall()
            values = {item["event_date"]: int(item["minutes"]) for item in rows}
            return [
                TrendPointOut(
                    label=f"{(start + timedelta(days=offset)).month}/{(start + timedelta(days=offset)).day}",
                    value=values.get((start + timedelta(days=offset)).isoformat(), 0),
                )
                for offset in range(days)
            ]

        students.append(
            WarningStudentOut(
                student_id=int(row["student_id"]),
                display_name=row["display_name"],
                risk=risk,
                reason=reason,
                last_active=last_raw,
                mastery=display_mastery,
                week_minutes=int(row["week_minutes"]),
                wrong_count=max(0, week_cards - week_correct),
                completion=min(100, int(row["week_active_days"]) * 20),
                activities=activities,
                weak_points=weak_points,
                trend=trend,
                trend30=long_trend(30),
                trend90=long_trend(90),
                status=actions.get(int(row["student_id"]), default_status),
            )
        )
    order = {"high": 0, "medium": 1, "low": 2}
    students.sort(key=lambda item: (order[item.risk], item.mastery))
    return students


@router.get("/classes/{class_id}/warnings", response_model=WarningListOut)
def warnings(
    class_id: int,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> WarningListOut:
    cls = _owned_class(conn, user, class_id)
    students = _warning_rows(conn, cls)
    return WarningListOut(
        class_id=class_id,
        total=len(students),
        high=sum(1 for item in students if item.risk == "high"),
        medium=sum(1 for item in students if item.risk == "medium"),
        low=sum(1 for item in students if item.risk == "low"),
        students=students,
    )


@router.post("/classes/{class_id}/warnings/{student_id}/action",
             response_model=WarningActionResultOut)
def warning_action(
    class_id: int,
    student_id: int,
    payload: WarningActionIn,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> WarningActionResultOut:
    cls = _owned_class(conn, user, class_id)
    member = conn.execute(
        "SELECT 1 FROM class_members WHERE class_id = ? AND student_id = ?",
        (class_id, student_id),
    ).fetchone()
    if member is None:
        raise HTTPException(status_code=404, detail="学生不在本班")
    with conn:
        conn.execute(
            """
            INSERT INTO class_warning_actions
                (class_id, student_id, tenant_id, status, teacher_id, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (class_id, student_id) DO UPDATE SET
                status = excluded.status,
                teacher_id = excluded.teacher_id,
                updated_at = excluded.updated_at
            """,
            (class_id, student_id, cls["tenant_id"], payload.status, user["id"], iso_utc()),
        )
        _audit(conn, cls["tenant_id"], user["id"], "warning.action",
               f"class_id={class_id}, student_id={student_id}, status={payload.status}")
    return WarningActionResultOut(updated=1)


@router.post("/classes/{class_id}/warnings/action", response_model=WarningActionResultOut)
def warning_batch_action(
    class_id: int,
    payload: WarningBatchIn,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> WarningActionResultOut:
    cls = _owned_class(conn, user, class_id)
    placeholders = ",".join("?" for _ in payload.student_ids)
    allowed = {
        int(row["student_id"])
        for row in conn.execute(
            f"SELECT student_id FROM class_members WHERE class_id = ? AND student_id IN ({placeholders})",
            (class_id, *payload.student_ids),
        ).fetchall()
    }
    ids = [student_id for student_id in dict.fromkeys(payload.student_ids) if student_id in allowed]
    if not ids:
        raise HTTPException(status_code=404, detail="没有可更新的学生")
    with conn:
        for student_id in ids:
            conn.execute(
                """
                INSERT INTO class_warning_actions
                    (class_id, student_id, tenant_id, status, teacher_id, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (class_id, student_id) DO UPDATE SET
                    status = excluded.status,
                    teacher_id = excluded.teacher_id,
                    updated_at = excluded.updated_at
                """,
                (class_id, student_id, cls["tenant_id"], payload.status, user["id"], iso_utc()),
            )
        _audit(conn, cls["tenant_id"], user["id"], "warning.batch_action",
               f"class_id={class_id}, count={len(ids)}, status={payload.status}")
    return WarningActionResultOut(updated=len(ids))


# ---------------------------------------------------------------------------
# 教师概览
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/dashboard", response_model=TeacherDashboardOut)
def teacher_dashboard(
    class_id: int,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> TeacherDashboardOut:
    cls = _owned_class(conn, user, class_id)
    class_row = _class_row(conn, class_id)
    total = _member_count(conn, class_id)
    today = _today()
    trend_start = today - timedelta(days=6)
    trend_end = today
    active_today = conn.execute(
        """
        SELECT COUNT(DISTINCT student_id) FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date = ?
        """,
        (class_id, cls["tenant_id"], today.isoformat()),
    ).fetchone()[0]
    trend_rows = conn.execute(
        """
        SELECT event_date, COUNT(DISTINCT student_id) AS active
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        GROUP BY event_date
        """,
        (class_id, cls["tenant_id"], trend_start.isoformat(), trend_end.isoformat()),
    ).fetchall()
    trend_map = {row["event_date"]: int(row["active"]) for row in trend_rows}
    trend = [
        TrendPointOut(
            label=f"{(trend_start + timedelta(days=offset)).month}/{(trend_start + timedelta(days=offset)).day}",
            value=round(trend_map.get((trend_start + timedelta(days=offset)).isoformat(), 0) * 100 / max(1, total)),
        )
        for offset in range(7)
    ]
    trend30_start = today - timedelta(days=29)
    trend30_rows = conn.execute(
        """
        SELECT event_date, COUNT(DISTINCT student_id) AS active
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        GROUP BY event_date
        """,
        (class_id, cls["tenant_id"], trend30_start.isoformat(), today.isoformat()),
    ).fetchall()
    trend30_map = {row["event_date"]: int(row["active"]) for row in trend30_rows}
    trend30 = [
        TrendPointOut(
            label=f"{(trend30_start + timedelta(days=offset)).month}/{(trend30_start + timedelta(days=offset)).day}",
            value=round(trend30_map.get((trend30_start + timedelta(days=offset)).isoformat(), 0) * 100 / max(1, total)),
        )
        for offset in range(30)
    ]
    accuracy_row = conn.execute(
        """
        SELECT COALESCE(SUM(cards_reviewed), 0) AS cards,
               COALESCE(SUM(correct_count), 0) AS correct
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        """,
        (class_id, cls["tenant_id"], trend_start.isoformat(), trend_end.isoformat()),
    ).fetchone()
    cards = int(accuracy_row["cards"])
    correct = int(accuracy_row["correct"])
    mastery = round(correct * 100 / cards) if cards else 0
    warning_students = _warning_rows(conn, cls)
    warning_count = sum(1 for item in warning_students if item.risk == "high")

    recent_rows = conn.execute(
        """
        SELECT u.id AS student_id, u.display_name, e.event_date, e.minutes, e.cards_reviewed
        FROM study_events e JOIN users u ON u.id = e.student_id
        WHERE e.class_id = ? AND e.tenant_id = ?
        ORDER BY e.event_date DESC, e.id DESC
        LIMIT 5
        """,
        (class_id, cls["tenant_id"]),
    ).fetchall()
    recent = [
        RecentSubmissionOut(
            student_id=int(row["student_id"]),
            name=row["display_name"],
            title=f"完成了 {int(row['minutes'])} 分钟学习",
            time=_date_label(row["event_date"]),
        )
        for row in recent_rows
    ]
    announcement_row = conn.execute(
        """
        SELECT title, created_at FROM class_posts
        WHERE class_id = ? AND tenant_id = ?
        ORDER BY id DESC LIMIT 1
        """,
        (class_id, cls["tenant_id"]),
    ).fetchone()
    return TeacherDashboardOut(
        class_id=class_id,
        teacher_name=class_row["teacher_name"],
        college=class_row["tenant_name"],
        class_name=class_row["name"],
        student_count=total,
        active_today=int(active_today),
        active_rate=round(active_today * 100 / max(1, total), 1),
        mastery=mastery,
        warning_count=warning_count,
        trend=trend,
        trend30=trend30,
        recent_submissions=recent,
        announcement=announcement_row["title"] if announcement_row else "暂无班级公告",
        announcement_date=_date_label(announcement_row["created_at"] if announcement_row else None),
    )


# ---------------------------------------------------------------------------
# 学生详情
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/students/{student_id}", response_model=StudentDetailOut)
def student_detail(
    class_id: int,
    student_id: int,
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> StudentDetailOut:
    cls = _owned_class(conn, user, class_id)
    member = conn.execute(
        """
        SELECT u.id, u.display_name FROM class_members m
        JOIN users u ON u.id = m.student_id
        WHERE m.class_id = ? AND m.student_id = ?
        """,
        (class_id, student_id),
    ).fetchone()
    if member is None:
        raise HTTPException(status_code=404, detail="学生不在本班")
    week_start = _week_start()
    week_end = week_start + timedelta(days=6)
    agg = conn.execute(
        """
        SELECT COALESCE(SUM(minutes), 0) AS minutes,
               COALESCE(SUM(cards_reviewed), 0) AS cards,
               COALESCE(SUM(correct_count), 0) AS correct,
               COUNT(DISTINCT event_date) AS active_days
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND student_id = ?
          AND event_date BETWEEN ? AND ?
        """,
        (class_id, cls["tenant_id"], student_id, week_start.isoformat(), week_end.isoformat()),
    ).fetchone()
    cards = int(agg["cards"])
    correct = int(agg["correct"])
    accuracy = correct / cards if cards else 0.0
    event_rows = conn.execute(
        """
        SELECT event_date, minutes, cards_reviewed FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND student_id = ?
        ORDER BY event_date DESC LIMIT 4
        """,
        (class_id, cls["tenant_id"], student_id),
    ).fetchall()
    activities = [
        StudentActivityOut(
            text=f"完成了 {int(row['minutes'])} 分钟学习 · {int(row['cards_reviewed'])} 题",
            time=_date_label(row["event_date"]),
            kind="note" if int(row["cards_reviewed"]) > 0 else "video",
        )
        for row in event_rows
    ]
    weak_rows = conn.execute(
        """
        SELECT name, mastery FROM student_weak_points
        WHERE class_id = ? AND student_id = ?
        ORDER BY mastery ASC, id ASC LIMIT 5
        """,
        (class_id, student_id),
    ).fetchall()
    trend_rows = conn.execute(
        """
        SELECT event_date, minutes FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND student_id = ?
          AND event_date BETWEEN ? AND ?
        """,
        (class_id, cls["tenant_id"], student_id, week_start.isoformat(), week_end.isoformat()),
    ).fetchall()
    trend_map = {row["event_date"]: int(row["minutes"]) for row in trend_rows}
    trend = [
        TrendPointOut(
            label=f"{(week_start + timedelta(days=offset)).month}/{(week_start + timedelta(days=offset)).day}",
            value=trend_map.get((week_start + timedelta(days=offset)).isoformat(), 0),
        )
        for offset in range(7)
    ]
    return StudentDetailOut(
        student_id=student_id,
        name=member["display_name"],
        student_no=f"2024{student_id:06d}",
        class_name=cls["name"],
        week_minutes=int(agg["minutes"]),
        mastery=round(accuracy * 100) if cards else 0,
        wrong_count=max(0, cards - correct),
        completion=min(100, int(agg["active_days"]) * 20),
        activities=activities,
        weak_points=[StudentWeakPointOut(name=row["name"], mastery=int(row["mastery"])) for row in weak_rows],
        trend=trend,
    )


# ---------------------------------------------------------------------------
# 班级动态
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/feed", response_model=FeedOut)
def class_feed(
    class_id: int,
    user: CurrentUser,
    conn: sqlite3.Connection = Depends(get_conn),
) -> FeedOut:
    cls = _class_for_user(conn, user, class_id)
    since = (_today() - timedelta(days=6)).isoformat()
    event_rows = conn.execute(
        """
        SELECT u.display_name, e.event_date, e.minutes, e.cards_reviewed
        FROM study_events e JOIN users u ON u.id = e.student_id
        WHERE e.class_id = ? AND e.tenant_id = ? AND e.event_date >= ?
        ORDER BY e.event_date DESC, e.id DESC LIMIT 20
        """,
        (class_id, cls["tenant_id"], since),
    ).fetchall()
    items = [
        FeedItemOut(
            name=row["display_name"],
            action="完成了今日学习",
            target=f"{int(row['minutes'])} 分钟 · {int(row['cards_reviewed'])} 题",
            course="《班级学习》",
            time=_date_label(row["event_date"]),
            likes=0,
            comments=0,
            type="task",
        )
        for row in event_rows
    ]
    post_rows = conn.execute(
        """
        SELECT p.title, p.kind, p.created_at, u.display_name
        FROM class_posts p JOIN users u ON u.id = p.teacher_id
        WHERE p.class_id = ? AND p.tenant_id = ?
        ORDER BY p.id DESC LIMIT 10
        """,
        (class_id, cls["tenant_id"]),
    ).fetchall()
    items.extend(
        FeedItemOut(
            name=row["display_name"],
            action="发布了作业" if row["kind"] == "assignment" else "发布了公告",
            target=row["title"],
            course="班级",
            time=_date_label(row["created_at"]),
            likes=0,
            comments=0,
            type="task" if row["kind"] == "assignment" else "note",
        )
        for row in post_rows
    )
    return FeedOut(class_id=class_id, items=items)
