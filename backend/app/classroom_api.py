"""D4 班级共学 / 匿名问答 / 教师运营 / 周报导出路由。"""
from __future__ import annotations

import csv
import hashlib
import io
import os
import sqlite3
from datetime import date, timedelta

from fastapi import APIRouter, Depends, HTTPException, Query, Response, status
from fastapi.responses import JSONResponse

from .api import (
    MIN_ROSTER_K,
    SUPPRESSION_REASON,
    _audit,
    _owned_class,
    build_weekly_report,
)
from .classroom_schemas import (
    CO_STUDY_PRIVACY_NOTE,
    QA_PRIVACY_NOTE,
    ClassTrendsOut,
    CoStudyGoalOut,
    CoStudyOverviewOut,
    GoalCreateIn,
    LeaveOut,
    ModerationActionIn,
    ModerationOverviewOut,
    ModerationReportRow,
    ModerationResultOut,
    OptOutOut,
    PostCreateIn,
    PostDeleteOut,
    PostOut,
    QaAnswerIn,
    QaAnswerOut,
    QaDeleteOut,
    QaListOut,
    QaQuestionIn,
    QaQuestionOut,
    QaReportIn,
    QaReportOut,
    ReferralBasisOut,
    ReferralOut,
    ReferralSuggestionOut,
    TrendWeekOut,
)
from .db import get_conn
from .schemas import WeeklyReportOut
from .security import CurrentUser, iso_utc, require_student, require_teacher

router = APIRouter(prefix="/api")

ANON_SALT = os.getenv("POXIAO_ANON_SALT", "poxiao-anon-v1")


# ---------------------------------------------------------------------------
# 通用辅助
# ---------------------------------------------------------------------------


def _current_week_start(today: date | None = None) -> date:
    today = today or date.today()
    return today - timedelta(days=today.weekday())


def _member_class(conn: sqlite3.Connection, user: dict, class_id: int) -> sqlite3.Row:
    """学生视角：必须属于该班级且租户一致；其他情况统一 404。"""
    if user["tenant_id"] is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND,
                            detail="班级不存在或无权访问")
    row = conn.execute(
        """
        SELECT c.* FROM classes c
        JOIN class_members m ON m.class_id = c.id
        WHERE c.id = ? AND c.tenant_id = ? AND m.student_id = ?
        """,
        (class_id, user["tenant_id"], user["id"]),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND,
                            detail="班级不存在或无权访问")
    return row


def _readable_class(conn: sqlite3.Connection, user: dict, class_id: int) -> sqlite3.Row:
    """教师看自己的班，学生看自己加入的班。"""
    if user["role"] == "teacher":
        return _owned_class(conn, user, class_id)
    return _member_class(conn, user, class_id)


def _member_count(conn: sqlite3.Connection, class_id: int) -> int:
    return int(conn.execute(
        "SELECT COUNT(*) FROM class_members WHERE class_id = ?", (class_id,)
    ).fetchone()[0])


def _anonymous_alias(tenant_id: int, class_id: int, user_id: int) -> str:
    """按 (租户, 班级, 用户) 生成稳定匿名代号；跨班级不可关联。"""
    digest = hashlib.sha256(
        f"{ANON_SALT}:{tenant_id}:{class_id}:{user_id}".encode("utf-8")
    ).hexdigest()
    return "同学#" + digest[:4].upper()


def _delete_reports_for_targets(conn: sqlite3.Connection, class_id: int,
                                question_ids: list[int],
                                answer_ids: list[int]) -> None:
    if question_ids:
        marks = ",".join("?" for _ in question_ids)
        conn.execute(
            f"DELETE FROM qa_reports WHERE class_id = ? AND target_type = 'question' "
            f"AND target_id IN ({marks})",
            (class_id, *question_ids),
        )
    if answer_ids:
        marks = ",".join("?" for _ in answer_ids)
        conn.execute(
            f"DELETE FROM qa_reports WHERE class_id = ? AND target_type = 'answer' "
            f"AND target_id IN ({marks})",
            (class_id, *answer_ids),
        )


def _csv_cell(value: object) -> object:
    """防止 CSV 公式注入（Excel 对 = + - @ 开头的文本会当公式执行）。"""
    if isinstance(value, str) and value[:1] in ("=", "+", "-", "@", "\t", "\r"):
        return "'" + value
    return value


# ---------------------------------------------------------------------------
# 离班
# ---------------------------------------------------------------------------


@router.post("/classes/{class_id}/leave", response_model=LeaveOut)
def leave_class(class_id: int, user: dict = Depends(require_student),
                conn: sqlite3.Connection = Depends(get_conn)) -> LeaveOut:
    """学生主动退班，幂等；退班时删除该班个人学习事件与匿名问答内容。"""
    cls = conn.execute("SELECT * FROM classes WHERE id = ?", (class_id,)).fetchone()
    if cls is None or user["tenant_id"] is None or cls["tenant_id"] != user["tenant_id"]:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND,
                            detail="班级不存在或无权访问")

    member = conn.execute(
        "SELECT 1 FROM class_members WHERE class_id = ? AND student_id = ?",
        (class_id, user["id"]),
    ).fetchone()
    if member is None:
        remaining = int(conn.execute(
            "SELECT COUNT(*) FROM class_members WHERE student_id = ?", (user["id"],)
        ).fetchone()[0])
        return LeaveOut(class_id=class_id, already_left=True, remaining_classes=remaining)

    with conn:
        question_ids = [r["id"] for r in conn.execute(
            "SELECT id FROM qa_questions WHERE class_id = ? AND author_id = ?",
            (class_id, user["id"]),
        ).fetchall()]
        answer_ids = [r["id"] for r in conn.execute(
            "SELECT id FROM qa_answers WHERE class_id = ? AND author_id = ?",
            (class_id, user["id"]),
        ).fetchall()]
        _delete_reports_for_targets(conn, class_id, question_ids, answer_ids)
        conn.execute("DELETE FROM qa_reports WHERE class_id = ? AND reporter_id = ?",
                     (class_id, user["id"]))
        conn.execute("DELETE FROM qa_answers WHERE class_id = ? AND author_id = ?",
                     (class_id, user["id"]))
        conn.execute("DELETE FROM qa_questions WHERE class_id = ? AND author_id = ?",
                     (class_id, user["id"]))
        conn.execute(
            """
            DELETE FROM class_goal_optouts
            WHERE student_id = ?
              AND goal_id IN (SELECT id FROM class_goals WHERE class_id = ?)
            """,
            (user["id"], class_id),
        )
        removed_events = conn.execute(
            "DELETE FROM study_events WHERE class_id = ? AND student_id = ?",
            (class_id, user["id"]),
        ).rowcount
        conn.execute("DELETE FROM class_members WHERE class_id = ? AND student_id = ?",
                     (class_id, user["id"]))

        # 保留 tenant 绑定，便于幂等退班；跨租户加入在“无任何班级”时允许重新绑定。
        remaining = int(conn.execute(
            "SELECT COUNT(*) FROM class_members WHERE student_id = ?", (user["id"],)
        ).fetchone()[0])
        _audit(conn, cls["tenant_id"], user["id"], "class.leave",
               f"class_id={class_id};removed_events={removed_events}")

    return LeaveOut(
        class_id=class_id,
        left=True,
        already_left=False,
        removed_events=int(removed_events or 0),
        remaining_classes=remaining,
    )


# ---------------------------------------------------------------------------
# 共学目标
# ---------------------------------------------------------------------------


def _goal_row(conn: sqlite3.Connection, class_id: int, goal_id: int) -> sqlite3.Row:
    row = conn.execute(
        "SELECT * FROM class_goals WHERE id = ? AND class_id = ?",
        (goal_id, class_id),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="共学目标不存在")
    return row


def _goal_out(conn: sqlite3.Connection, cls: sqlite3.Row, goal: sqlite3.Row,
              student_id: int | None = None) -> CoStudyGoalOut:
    class_id = cls["id"]
    member_count = _member_count(conn, class_id)
    opted_out_count = int(conn.execute(
        "SELECT COUNT(*) FROM class_goal_optouts WHERE goal_id = ?", (goal["id"],)
    ).fetchone()[0])
    participants = max(0, member_count - opted_out_count)

    progress = conn.execute(
        """
        SELECT COALESCE(SUM(e.minutes), 0) AS total_minutes, COUNT(*) AS total_tasks
        FROM study_events e
        WHERE e.class_id = ? AND e.tenant_id = ?
          AND e.event_date BETWEEN ? AND ?
          AND NOT EXISTS (
              SELECT 1 FROM class_goal_optouts o
              WHERE o.goal_id = ? AND o.student_id = e.student_id
          )
        """,
        (class_id, cls["tenant_id"], goal["period_start"], goal["period_end"], goal["id"]),
    ).fetchone()
    total = int(progress["total_minutes"] if goal["goal_type"] == "minutes"
                else progress["total_tasks"])
    target = int(goal["target_value"])
    percent = round(min(100.0, total * 100.0 / target), 1) if target else 0.0
    remaining = max(0, target - total)

    today = date.today()
    period_end = date.fromisoformat(goal["period_end"])
    days_left = max(0, (period_end - today).days + 1) if period_end >= today else 0
    if goal["status"] == "closed":
        state = "closed"
    elif total >= target:
        state = "completed"
    elif period_end < today:
        state = "expired"
    else:
        state = "active"

    opted_out_by_me = False
    if student_id is not None:
        opted_out_by_me = conn.execute(
            "SELECT 1 FROM class_goal_optouts WHERE goal_id = ? AND student_id = ?",
            (goal["id"], student_id),
        ).fetchone() is not None

    return CoStudyGoalOut(
        id=goal["id"],
        title=goal["title"],
        goal_type=goal["goal_type"],
        target_value=target,
        period_start=date.fromisoformat(goal["period_start"]),
        period_end=period_end,
        total_progress=total,
        participants=participants,
        opted_out_count=opted_out_count,
        percent=percent,
        remaining=remaining,
        days_left=days_left,
        state=state,
        opted_out_by_me=opted_out_by_me,
    )


def _goals_view(conn: sqlite3.Connection, cls: sqlite3.Row,
                student_id: int | None = None) -> CoStudyOverviewOut:
    rows = conn.execute(
        "SELECT * FROM class_goals WHERE class_id = ? ORDER BY id DESC", (cls["id"],)
    ).fetchall()
    return CoStudyOverviewOut(
        class_id=cls["id"],
        goals=[_goal_out(conn, cls, row, student_id) for row in rows],
    )


@router.post("/classes/{class_id}/goals", response_model=CoStudyGoalOut,
             status_code=status.HTTP_201_CREATED)
def create_goal(class_id: int, payload: GoalCreateIn,
                user: dict = Depends(require_teacher),
                conn: sqlite3.Connection = Depends(get_conn)) -> CoStudyGoalOut:
    """教师发布班级 7 天共学目标（时长或任务数）。"""
    cls = _owned_class(conn, user, class_id)
    start = payload.period_start or _current_week_start()
    if not (date(2000, 1, 1) <= start <= date(2100, 1, 1)):
        raise HTTPException(status_code=422, detail="period_start 超出允许范围")
    end = start + timedelta(days=6)

    duplicate = conn.execute(
        "SELECT 1 FROM class_goals WHERE class_id = ? AND period_start = ? AND status = 'active'",
        (class_id, start.isoformat()),
    ).fetchone()
    if duplicate:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT,
                            detail="该周期已有进行中的共学目标")

    with conn:
        goal_id = conn.execute(
            """
            INSERT INTO class_goals
                (tenant_id, class_id, created_by, title, goal_type, target_value,
                 period_start, period_end)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (cls["tenant_id"], class_id, user["id"], payload.title, payload.goal_type,
             payload.target_value, start.isoformat(), end.isoformat()),
        ).lastrowid
        _audit(conn, cls["tenant_id"], user["id"], "co_study.goal.create",
               f"class_id={class_id};goal_id={goal_id};type={payload.goal_type}")
    return _goal_out(conn, cls, _goal_row(conn, class_id, goal_id))


@router.get("/classes/{class_id}/co-study", response_model=CoStudyOverviewOut)
def co_study_overview(class_id: int, user: CurrentUser,
                      conn: sqlite3.Connection = Depends(get_conn)) -> CoStudyOverviewOut:
    """班级共学目标与聚合进度（教师/本班学生可见，只有聚合值）。"""
    cls = _readable_class(conn, user, class_id)
    student_id = user["id"] if user["role"] == "student" else None
    return _goals_view(conn, cls, student_id)


@router.post("/classes/{class_id}/goals/{goal_id}/close", response_model=CoStudyGoalOut)
def close_goal(class_id: int, goal_id: int, user: dict = Depends(require_teacher),
               conn: sqlite3.Connection = Depends(get_conn)) -> CoStudyGoalOut:
    cls = _owned_class(conn, user, class_id)
    goal = _goal_row(conn, class_id, goal_id)
    with conn:
        conn.execute("UPDATE class_goals SET status = 'closed' WHERE id = ?", (goal_id,))
        _audit(conn, cls["tenant_id"], user["id"], "co_study.goal.close",
               f"class_id={class_id};goal_id={goal_id}")
    return _goal_out(conn, cls, _goal_row(conn, class_id, goal_id))


@router.post("/classes/{class_id}/goals/{goal_id}/opt-out", response_model=OptOutOut)
def opt_out_goal(class_id: int, goal_id: int, user: dict = Depends(require_student),
                 conn: sqlite3.Connection = Depends(get_conn)) -> OptOutOut:
    cls = _member_class(conn, user, class_id)
    _goal_row(conn, class_id, goal_id)
    already = conn.execute(
        "SELECT 1 FROM class_goal_optouts WHERE goal_id = ? AND student_id = ?",
        (goal_id, user["id"]),
    ).fetchone() is not None
    with conn:
        conn.execute(
            "INSERT OR IGNORE INTO class_goal_optouts (goal_id, student_id, tenant_id) "
            "VALUES (?, ?, ?)",
            (goal_id, user["id"], cls["tenant_id"]),
        )
        if not already:
            _audit(conn, cls["tenant_id"], user["id"], "co_study.opt_out",
                   f"class_id={class_id};goal_id={goal_id}")
    return OptOutOut(goal_id=goal_id, opted_out=True, already=already)


@router.post("/classes/{class_id}/goals/{goal_id}/opt-in", response_model=OptOutOut)
def opt_in_goal(class_id: int, goal_id: int, user: dict = Depends(require_student),
                conn: sqlite3.Connection = Depends(get_conn)) -> OptOutOut:
    cls = _member_class(conn, user, class_id)
    _goal_row(conn, class_id, goal_id)
    existed = conn.execute(
        "SELECT 1 FROM class_goal_optouts WHERE goal_id = ? AND student_id = ?",
        (goal_id, user["id"]),
    ).fetchone() is not None
    with conn:
        conn.execute(
            "DELETE FROM class_goal_optouts WHERE goal_id = ? AND student_id = ?",
            (goal_id, user["id"]),
        )
        if existed:
            _audit(conn, cls["tenant_id"], user["id"], "co_study.opt_in",
                   f"class_id={class_id};goal_id={goal_id}")
    return OptOutOut(goal_id=goal_id, opted_out=False, already=not existed)


# ---------------------------------------------------------------------------
# 匿名问答
# ---------------------------------------------------------------------------


def _qa_count_map(conn: sqlite3.Connection, class_id: int) -> dict[str, int]:
    counts = {
        "questions_visible": 0, "questions_hidden": 0, "questions_deleted": 0,
        "answers_visible": 0, "answers_hidden": 0, "answers_deleted": 0,
        "open_reports": 0,
    }
    for row in conn.execute(
        "SELECT status, COUNT(*) AS n FROM qa_questions WHERE class_id = ? GROUP BY status",
        (class_id,),
    ):
        counts[f"questions_{row['status']}"] = int(row["n"])
    for row in conn.execute(
        "SELECT status, COUNT(*) AS n FROM qa_answers WHERE class_id = ? GROUP BY status",
        (class_id,),
    ):
        counts[f"answers_{row['status']}"] = int(row["n"])
    counts["open_reports"] = int(conn.execute(
        "SELECT COUNT(*) FROM qa_reports WHERE class_id = ? AND status = 'open'",
        (class_id,),
    ).fetchone()[0])
    return counts


def _visible_question(conn: sqlite3.Connection, cls: sqlite3.Row,
                      question_id: int) -> sqlite3.Row:
    row = conn.execute(
        """
        SELECT * FROM qa_questions
        WHERE id = ? AND class_id = ? AND tenant_id = ? AND status = 'visible'
        """,
        (question_id, cls["id"], cls["tenant_id"]),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="问题不存在")
    return row


def _visible_answer(conn: sqlite3.Connection, cls: sqlite3.Row,
                    answer_id: int) -> sqlite3.Row:
    row = conn.execute(
        """
        SELECT a.* FROM qa_answers a
        JOIN qa_questions q ON q.id = a.question_id
        WHERE a.id = ? AND a.class_id = ? AND a.tenant_id = ?
          AND a.status = 'visible' AND q.status = 'visible'
        """,
        (answer_id, cls["id"], cls["tenant_id"]),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="回答不存在")
    return row


@router.get("/classes/{class_id}/qa/questions", response_model=QaListOut)
def list_questions(class_id: int, limit: int = Query(50, ge=1, le=100),
                   user: dict = Depends(require_student),
                   conn: sqlite3.Connection = Depends(get_conn)) -> QaListOut:
    """本班匿名问答列表。仅学生可见；教师端不返回任何问答正文。"""
    cls = _member_class(conn, user, class_id)
    question_rows = conn.execute(
        """
        SELECT id, alias, body, created_at FROM qa_questions
        WHERE class_id = ? AND tenant_id = ? AND status = 'visible'
        ORDER BY id DESC LIMIT ?
        """,
        (class_id, cls["tenant_id"], limit),
    ).fetchall()
    ids = [row["id"] for row in question_rows]
    answer_map: dict[int, list[QaAnswerOut]] = {qid: [] for qid in ids}
    if ids:
        marks = ",".join("?" for _ in ids)
        for row in conn.execute(
            f"""
            SELECT id, question_id, alias, body, created_at FROM qa_answers
            WHERE question_id IN ({marks}) AND status = 'visible'
            ORDER BY id ASC
            """,
            tuple(ids),
        ):
            answer_map[row["question_id"]].append(QaAnswerOut(
                id=row["id"], alias=row["alias"], body=row["body"],
                created_at=row["created_at"],
            ))
    return QaListOut(
        class_id=class_id,
        questions=[
            QaQuestionOut(
                id=row["id"], alias=row["alias"], body=row["body"],
                created_at=row["created_at"], answers=answer_map[row["id"]],
            )
            for row in question_rows
        ],
    )


@router.post("/classes/{class_id}/qa/questions", response_model=QaQuestionOut,
             status_code=status.HTTP_201_CREATED)
def ask_question(class_id: int, payload: QaQuestionIn,
                 user: dict = Depends(require_student),
                 conn: sqlite3.Connection = Depends(get_conn)) -> QaQuestionOut:
    """学生匿名提问；服务端生成稳定匿名代号，绝不保存/返回真实姓名。"""
    cls = _member_class(conn, user, class_id)
    alias = _anonymous_alias(cls["tenant_id"], class_id, user["id"])
    with conn:
        question_id = conn.execute(
            """
            INSERT INTO qa_questions (tenant_id, class_id, author_id, alias, body)
            VALUES (?, ?, ?, ?, ?)
            """,
            (cls["tenant_id"], class_id, user["id"], alias, payload.body),
        ).lastrowid
        _audit(conn, cls["tenant_id"], user["id"], "qa.question",
               f"class_id={class_id};question_id={question_id}")
    row = conn.execute(
        "SELECT id, alias, body, created_at FROM qa_questions WHERE id = ?",
        (question_id,),
    ).fetchone()
    return QaQuestionOut(
        id=row["id"], alias=row["alias"], body=row["body"], created_at=row["created_at"],
    )


@router.post("/classes/{class_id}/qa/questions/{question_id}/answers",
             response_model=QaAnswerOut, status_code=status.HTTP_201_CREATED)
def answer_question(class_id: int, question_id: int, payload: QaAnswerIn,
                    user: dict = Depends(require_student),
                    conn: sqlite3.Connection = Depends(get_conn)) -> QaAnswerOut:
    cls = _member_class(conn, user, class_id)
    _visible_question(conn, cls, question_id)
    alias = _anonymous_alias(cls["tenant_id"], class_id, user["id"])
    with conn:
        answer_id = conn.execute(
            """
            INSERT INTO qa_answers
                (tenant_id, class_id, question_id, author_id, alias, body)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            (cls["tenant_id"], class_id, question_id, user["id"], alias, payload.body),
        ).lastrowid
        _audit(conn, cls["tenant_id"], user["id"], "qa.answer",
               f"class_id={class_id};question_id={question_id};answer_id={answer_id}")
    row = conn.execute(
        "SELECT id, alias, body, created_at FROM qa_answers WHERE id = ?", (answer_id,)
    ).fetchone()
    return QaAnswerOut(
        id=row["id"], alias=row["alias"], body=row["body"], created_at=row["created_at"],
    )


def _report_target(conn: sqlite3.Connection, cls: sqlite3.Row, user: dict,
                   target_type: str, target_id: int, payload: QaReportIn) -> QaReportOut:
    if target_type == "question":
        _visible_question(conn, cls, target_id)
    else:
        _visible_answer(conn, cls, target_id)
    already = conn.execute(
        """
        SELECT id, status FROM qa_reports
        WHERE target_type = ? AND target_id = ? AND reporter_id = ?
        """,
        (target_type, target_id, user["id"]),
    ).fetchone()
    if already:
        return QaReportOut(
            report_id=already["id"], target_type=target_type, target_id=target_id,
            status=already["status"], already_reported=True,
        )
    with conn:
        report_id = conn.execute(
            """
            INSERT INTO qa_reports
                (tenant_id, class_id, reporter_id, target_type, target_id, reason, detail)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            (cls["tenant_id"], cls["id"], user["id"], target_type, target_id,
             payload.reason, payload.detail),
        ).lastrowid
        _audit(conn, cls["tenant_id"], user["id"], "qa.report",
               f"class_id={cls['id']};target={target_type}:{target_id};reason={payload.reason}")
    return QaReportOut(
        report_id=report_id, target_type=target_type, target_id=target_id, status="open",
    )


@router.post("/classes/{class_id}/qa/questions/{question_id}/report",
             response_model=QaReportOut)
def report_question(class_id: int, question_id: int, payload: QaReportIn,
                    user: dict = Depends(require_student),
                    conn: sqlite3.Connection = Depends(get_conn)) -> QaReportOut:
    cls = _member_class(conn, user, class_id)
    return _report_target(conn, cls, user, "question", question_id, payload)


@router.post("/classes/{class_id}/qa/answers/{answer_id}/report",
             response_model=QaReportOut)
def report_answer(class_id: int, answer_id: int, payload: QaReportIn,
                  user: dict = Depends(require_student),
                  conn: sqlite3.Connection = Depends(get_conn)) -> QaReportOut:
    cls = _member_class(conn, user, class_id)
    return _report_target(conn, cls, user, "answer", answer_id, payload)


@router.post("/classes/{class_id}/qa/questions/{question_id}/delete",
             response_model=QaDeleteOut)
def delete_own_question(class_id: int, question_id: int,
                        user: dict = Depends(require_student),
                        conn: sqlite3.Connection = Depends(get_conn)) -> QaDeleteOut:
    """作者删除自己的问题；正文立即清空（软状态保留用于审计）。"""
    cls = _member_class(conn, user, class_id)
    row = conn.execute(
        "SELECT author_id, status FROM qa_questions WHERE id = ? AND class_id = ?",
        (question_id, class_id),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="问题不存在")
    if row["author_id"] != user["id"]:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="只能删除自己的内容")
    if row["status"] == "deleted":
        return QaDeleteOut(deleted=True, target_type="question", target_id=question_id)

    with conn:
        answer_ids = [r["id"] for r in conn.execute(
            "SELECT id FROM qa_answers WHERE question_id = ?", (question_id,)
        ).fetchall()]
        _delete_reports_for_targets(conn, class_id, [question_id], answer_ids)
        conn.execute(
            "UPDATE qa_answers SET status = 'deleted', body = '' WHERE question_id = ?",
            (question_id,),
        )
        conn.execute(
            "UPDATE qa_questions SET status = 'deleted', body = '' WHERE id = ?",
            (question_id,),
        )
        _audit(conn, cls["tenant_id"], user["id"], "qa.delete",
               f"class_id={class_id};question_id={question_id}")
    return QaDeleteOut(deleted=True, target_type="question", target_id=question_id)


@router.post("/classes/{class_id}/qa/answers/{answer_id}/delete",
             response_model=QaDeleteOut)
def delete_own_answer(class_id: int, answer_id: int,
                      user: dict = Depends(require_student),
                      conn: sqlite3.Connection = Depends(get_conn)) -> QaDeleteOut:
    cls = _member_class(conn, user, class_id)
    row = conn.execute(
        "SELECT author_id, status FROM qa_answers WHERE id = ? AND class_id = ?",
        (answer_id, class_id),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="回答不存在")
    if row["author_id"] != user["id"]:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="只能删除自己的内容")
    if row["status"] == "deleted":
        return QaDeleteOut(deleted=True, target_type="answer", target_id=answer_id)

    with conn:
        _delete_reports_for_targets(conn, class_id, [], [answer_id])
        conn.execute(
            "UPDATE qa_answers SET status = 'deleted', body = '' WHERE id = ?",
            (answer_id,),
        )
        _audit(conn, cls["tenant_id"], user["id"], "qa.delete",
               f"class_id={class_id};answer_id={answer_id}")
    return QaDeleteOut(deleted=True, target_type="answer", target_id=answer_id)


@router.get("/classes/{class_id}/qa/moderation", response_model=ModerationOverviewOut)
def qa_moderation_overview(class_id: int,
                           include_resolved: bool = Query(False),
                           user: dict = Depends(require_teacher),
                           conn: sqlite3.Connection = Depends(get_conn)
                           ) -> ModerationOverviewOut:
    """教师审核面板：只返回举报元数据与计数，不返回问答正文或任何学生标识。"""
    cls = _owned_class(conn, user, class_id)
    rows = conn.execute(
        """
        SELECT r.id AS report_id, r.target_type, r.target_id, r.reason, r.status,
               r.created_at,
               (SELECT COUNT(*) FROM qa_reports r2
                 WHERE r2.class_id = r.class_id AND r2.target_type = r.target_type
                   AND r2.target_id = r.target_id) AS report_count
        FROM qa_reports r
        WHERE r.class_id = ? AND (? = 1 OR r.status = 'open')
        ORDER BY r.id DESC LIMIT 100
        """,
        (class_id, 1 if include_resolved else 0),
    ).fetchall()
    return ModerationOverviewOut(
        class_id=class_id,
        counts=_qa_count_map(conn, class_id),
        reports=[
            ModerationReportRow(
                report_id=row["report_id"], target_type=row["target_type"],
                target_id=row["target_id"], reason=row["reason"], status=row["status"],
                report_count=row["report_count"], created_at=row["created_at"],
            )
            for row in rows
        ],
        privacy_note=QA_PRIVACY_NOTE,
    )


@router.post("/classes/{class_id}/qa/moderation", response_model=ModerationResultOut)
def moderate_qa(class_id: int, payload: ModerationActionIn,
                user: dict = Depends(require_teacher),
                conn: sqlite3.Connection = Depends(get_conn)) -> ModerationResultOut:
    """教师隐藏/恢复/删除被举报内容；不读取也不返回内容正文。"""
    cls = _owned_class(conn, user, class_id)
    table = "qa_questions" if payload.target_type == "question" else "qa_answers"
    target = conn.execute(
        f"SELECT id, status FROM {table} WHERE id = ? AND class_id = ? AND tenant_id = ?",
        (payload.target_id, class_id, cls["tenant_id"]),
    ).fetchone()
    if target is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="目标内容不存在")

    with conn:
        if payload.action == "delete":
            if payload.target_type == "question":
                answer_ids = [r["id"] for r in conn.execute(
                    "SELECT id FROM qa_answers WHERE question_id = ?", (payload.target_id,)
                ).fetchall()]
                _delete_reports_for_targets(conn, class_id, [payload.target_id], answer_ids)
                conn.execute("DELETE FROM qa_questions WHERE id = ?", (payload.target_id,))
            else:
                _delete_reports_for_targets(conn, class_id, [], [payload.target_id])
                conn.execute("DELETE FROM qa_answers WHERE id = ?", (payload.target_id,))
            resolved = 0
            new_status = "deleted"
        else:
            new_status = "hidden" if payload.action == "hide" else "visible"
            conn.execute(f"UPDATE {table} SET status = ? WHERE id = ?",
                         (new_status, payload.target_id))
            resolved = conn.execute(
                """
                UPDATE qa_reports SET status = 'resolved'
                WHERE class_id = ? AND target_type = ? AND target_id = ? AND status = 'open'
                """,
                (class_id, payload.target_type, payload.target_id),
            ).rowcount
        _audit(conn, cls["tenant_id"], user["id"], "qa.moderate",
               f"class_id={class_id};target={payload.target_type}:{payload.target_id};"
               f"action={payload.action}")

    return ModerationResultOut(
        target_type=payload.target_type,
        target_id=payload.target_id,
        action=payload.action,
        status=new_status,
        resolved_reports=int(resolved or 0),
    )


# ---------------------------------------------------------------------------
# 作业 / 通知
# ---------------------------------------------------------------------------


def _post_out(row: sqlite3.Row) -> PostOut:
    return PostOut(
        id=row["id"], class_id=row["class_id"], kind=row["kind"], title=row["title"],
        body=row["body"],
        due_date=date.fromisoformat(row["due_date"]) if row["due_date"] else None,
        created_at=row["created_at"],
    )


@router.post("/classes/{class_id}/posts", response_model=PostOut,
             status_code=status.HTTP_201_CREATED)
def create_post(class_id: int, payload: PostCreateIn,
                user: dict = Depends(require_teacher),
                conn: sqlite3.Connection = Depends(get_conn)) -> PostOut:
    cls = _owned_class(conn, user, class_id)
    with conn:
        post_id = conn.execute(
            """
            INSERT INTO class_posts (tenant_id, class_id, teacher_id, kind, title, body, due_date)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            (cls["tenant_id"], class_id, user["id"], payload.kind, payload.title,
             payload.body, payload.due_date.isoformat() if payload.due_date else None),
        ).lastrowid
        _audit(conn, cls["tenant_id"], user["id"], "class.post.create",
               f"class_id={class_id};post_id={post_id};kind={payload.kind}")
    return _post_out(conn.execute("SELECT * FROM class_posts WHERE id = ?",
                                  (post_id,)).fetchone())


@router.get("/classes/{class_id}/posts", response_model=list[PostOut])
def list_posts(class_id: int, user: CurrentUser,
               conn: sqlite3.Connection = Depends(get_conn)) -> list[PostOut]:
    _readable_class(conn, user, class_id)
    rows = conn.execute(
        "SELECT * FROM class_posts WHERE class_id = ? ORDER BY id DESC LIMIT 100",
        (class_id,),
    ).fetchall()
    return [_post_out(row) for row in rows]


@router.post("/classes/{class_id}/posts/{post_id}/delete", response_model=PostDeleteOut)
def delete_post(class_id: int, post_id: int, user: dict = Depends(require_teacher),
                conn: sqlite3.Connection = Depends(get_conn)) -> PostDeleteOut:
    cls = _owned_class(conn, user, class_id)
    row = conn.execute(
        "SELECT 1 FROM class_posts WHERE id = ? AND class_id = ?", (post_id, class_id)
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="通知不存在")
    with conn:
        conn.execute("DELETE FROM class_posts WHERE id = ?", (post_id,))
        _audit(conn, cls["tenant_id"], user["id"], "class.post.delete",
               f"class_id={class_id};post_id={post_id}")
    return PostDeleteOut(deleted=True, post_id=post_id)


# ---------------------------------------------------------------------------
# 聚合趋势与转介建议
# ---------------------------------------------------------------------------


def _week_metrics(conn: sqlite3.Connection, cls: sqlite3.Row,
                  week_start: date) -> dict[str, object]:
    week_end = week_start + timedelta(days=6)
    start_s, end_s = week_start.isoformat(), week_end.isoformat()
    total_students = _member_count(conn, cls["id"])
    row = conn.execute(
        """
        SELECT COUNT(DISTINCT student_id) AS active_students,
               COALESCE(SUM(minutes), 0) AS total_minutes,
               COALESCE(SUM(cards_reviewed), 0) AS cards_reviewed,
               COALESCE(SUM(correct_count), 0) AS correct_count
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        """,
        (cls["id"], cls["tenant_id"], start_s, end_s),
    ).fetchone()
    active = int(row["active_students"])
    minutes = int(row["total_minutes"])
    cards = int(row["cards_reviewed"])
    correct = int(row["correct_count"])
    return {
        "week_start": week_start,
        "week_end": week_end,
        "total_students": total_students,
        "active_students": active,
        "active_rate": round(active / total_students, 4) if total_students else 0.0,
        "total_minutes": minutes,
        "avg_minutes_per_active": round(minutes / active, 1) if active else 0.0,
        "cards_reviewed": cards,
        "review_accuracy": round(correct / cards, 4) if cards else 0.0,
    }


def _trend_weeks(conn: sqlite3.Connection, cls: sqlite3.Row,
                 weeks: int) -> list[TrendWeekOut]:
    latest_start = _current_week_start()
    start = latest_start - timedelta(days=7 * (weeks - 1))
    metrics = [_week_metrics(conn, cls, start + timedelta(days=7 * i))
               for i in range(weeks)]
    result: list[TrendWeekOut] = []
    for index, item in enumerate(metrics):
        direction = "flat"
        if index > 0:
            previous = metrics[index - 1]["total_minutes"]
            current = item["total_minutes"]
            if previous == 0:
                direction = "up" if current > 0 else "flat"
            else:
                ratio = (current - previous) / previous
                direction = "up" if ratio > 0.05 else "down" if ratio < -0.05 else "flat"
        result.append(TrendWeekOut(**item, direction=direction))
    return result


@router.get("/classes/{class_id}/trends", response_model=ClassTrendsOut)
def class_trends(class_id: int, weeks: int = Query(4, ge=1, le=8),
                 user: dict = Depends(require_teacher),
                 conn: sqlite3.Connection = Depends(get_conn)) -> ClassTrendsOut:
    """班级最近 N 周聚合趋势；不含任何个人行。"""
    cls = _owned_class(conn, user, class_id)
    return ClassTrendsOut(class_id=class_id, weeks=_trend_weeks(conn, cls, weeks))


@router.get("/classes/{class_id}/referrals", response_model=ReferralOut)
def class_referrals(class_id: int, user: dict = Depends(require_teacher),
                    conn: sqlite3.Connection = Depends(get_conn)) -> ReferralOut:
    """基于班级聚合趋势生成转介/关注建议；不针对个人，不返回个人明细。"""
    cls = _owned_class(conn, user, class_id)
    trend = _trend_weeks(conn, cls, 5)
    latest = trend[-1]
    prior = [item.total_minutes for item in trend[:-1] if item.total_minutes > 0]
    prior_avg = sum(prior) / len(prior) if prior else 0.0
    weeks_observed = sum(1 for item in trend if item.total_minutes > 0)

    suggestions: list[ReferralSuggestionOut] = []
    if latest.total_students < MIN_ROSTER_K:
        suggestions.append(ReferralSuggestionOut(
            id="privacy_small_class",
            level="info",
            title="班级规模较小，仅提供聚合建议",
            detail=f"当前班级 {latest.total_students} 人，低于 k={MIN_ROSTER_K} 的个人明细展示阈值。",
            action_hint="继续使用班级整体趋势做教学安排，不针对个人做推断。",
        ))

    if latest.total_minutes == 0:
        suggestions.append(ReferralSuggestionOut(
            id="no_activity",
            level="high",
            title="本周暂无学习记录",
            detail="最近一周没有收到任何班级学习汇总，可能是假期、设备或登录问题。",
            action_hint="先在班群确认是否正常使用，再决定是否调整共学目标。",
        ))
    elif latest.active_rate < 0.3:
        suggestions.append(ReferralSuggestionOut(
            id="very_low_active_rate",
            level="high",
            title="本周活跃率明显偏低",
            detail=f"本周活跃率 {round(latest.active_rate * 100)}%，低于 30%。",
            action_hint="建议在班会中重申共学目标，并了解是否存在集中性的时间冲突。",
        ))
    elif latest.active_rate < 0.6:
        suggestions.append(ReferralSuggestionOut(
            id="low_active_rate",
            level="medium",
            title="本周活跃率有提升空间",
            detail=f"本周活跃率 {round(latest.active_rate * 100)}%，建议关注班级整体节奏。",
            action_hint="可在课堂开始前用 2 分钟回顾共学目标，降低启动成本。",
        ))

    if prior_avg > 0 and latest.total_minutes < prior_avg * 0.8:
        suggestions.append(ReferralSuggestionOut(
            id="minutes_declining",
            level="medium",
            title="班级总时长较前几周下降",
            detail=f"本周总时长 {latest.total_minutes} 分钟，较近期均值下降超过 20%。",
            action_hint="检查作业冲突或考试周压力，必要时下调本周目标而不是加码。",
        ))

    if latest.cards_reviewed >= 20 and latest.review_accuracy < 0.7:
        suggestions.append(ReferralSuggestionOut(
            id="low_review_accuracy",
            level="medium",
            title="复习正确率偏低",
            detail=f"本周复习正确率 {round(latest.review_accuracy * 100)}%，低于 70%。",
            action_hint="安排一次错题复盘或知识点串讲，先保证理解再追求数量。",
        ))

    active_goal = conn.execute(
        """
        SELECT * FROM class_goals
        WHERE class_id = ? AND status = 'active'
        ORDER BY id DESC LIMIT 1
        """,
        (class_id,),
    ).fetchone()
    if active_goal is not None:
        goal = _goal_out(conn, cls, active_goal)
        if goal.state == "active" and goal.percent < 50 and goal.days_left <= 3:
            suggestions.append(ReferralSuggestionOut(
                id="goal_behind",
                level="medium",
                title="共学目标进度落后",
                detail=f"目标「{goal.title}」完成 {goal.percent}%，仅剩 {goal.days_left} 天。",
                action_hint="可在班级内提醒目标剩余量，或与学生讨论是否调整目标。",
            ))

    if not suggestions:
        if latest.active_rate >= 0.8 and latest.review_accuracy >= 0.8:
            suggestions.append(ReferralSuggestionOut(
                id="healthy_rhythm",
                level="positive",
                title="班级节奏稳定",
                detail="本周活跃率与复习正确率均保持在较高水平。",
                action_hint="保持当前节奏，可把精力放在拔高与个别自愿求助上。",
            ))
        else:
            suggestions.append(ReferralSuggestionOut(
                id="steady",
                level="info",
                title="暂未发现明显异常",
                detail="本周聚合指标处于常规区间。",
                action_hint="继续按计划推进共学目标，下周再观察趋势。",
            ))

    return ReferralOut(
        class_id=class_id,
        generated_at=iso_utc(),
        basis=ReferralBasisOut(
            total_students=latest.total_students,
            active_students=latest.active_students,
            active_rate=latest.active_rate,
            total_minutes=latest.total_minutes,
            avg_minutes_per_active=latest.avg_minutes_per_active,
            review_accuracy=latest.review_accuracy,
            weeks_observed=weeks_observed,
            latest_week_start=latest.week_start,
        ),
        suggestions=suggestions,
    )


# ---------------------------------------------------------------------------
# 周报导出 / 班级数据导出
# ---------------------------------------------------------------------------


def _weekly_csv(report: WeeklyReportOut) -> str:
    buffer = io.StringIO()
    writer = csv.writer(buffer, lineterminator="\n")
    writer.writerow(["南工破晓 · 班级周报"])
    writer.writerow(["班级", _csv_cell(report.class_name)])
    writer.writerow(["统计周期", f"{report.week_start.isoformat()} 至 {report.week_end.isoformat()}"])
    writer.writerow(["班级人数", report.total_students])
    writer.writerow(["活跃人数", report.active_students])
    writer.writerow(["总时长(分钟)", report.total_minutes])
    writer.writerow(["人均时长(分钟)", report.avg_minutes_per_active_student])
    writer.writerow(["复习卡片", report.cards_reviewed])
    writer.writerow(["正确数", report.correct_count])
    writer.writerow(["复习正确率", report.review_accuracy])
    writer.writerow(["个人明细已抑制", "是" if report.suppressed else "否"])
    if report.reason:
        writer.writerow(["抑制原因", _csv_cell(report.reason)])
    writer.writerow([])
    writer.writerow(["日期", "分钟", "活跃人数"])
    for point in report.daily:
        writer.writerow([point.date.isoformat(), point.minutes, point.active_students])
    writer.writerow([])
    if report.suppressed:
        writer.writerow([
            "个人明细",
            f"已按 k>={MIN_ROSTER_K} 隐私规则隐藏：{SUPPRESSION_REASON}",
        ])
    else:
        writer.writerow(["学生显示名", "分钟", "复习卡片", "正确数", "正确率", "活跃天数"])
        for student in report.students:
            writer.writerow([
                _csv_cell(student.display_name), student.minutes, student.cards_reviewed,
                student.correct_count, student.accuracy, student.active_days,
            ])
    return "\ufeff" + buffer.getvalue()


@router.get("/classes/{class_id}/weekly-report/export")
def export_weekly_report(
    class_id: int,
    week_start: date = Query(..., description="统计起始日，YYYY-MM-DD"),
    export_format: str = Query("json", alias="format", pattern="^(json|csv)$"),
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> Response:
    """教师导出周报：JSON（含隐私元数据）或 CSV（带 UTF-8 BOM）。"""
    cls = _owned_class(conn, user, class_id)
    report = build_weekly_report(conn, cls, week_start)
    with conn:
        _audit(conn, cls["tenant_id"], user["id"], "report.export",
               f"class_id={class_id};week_start={week_start.isoformat()};format={export_format}")
    headers = {"Cache-Control": "no-store", "X-Content-Type-Options": "nosniff"}
    if export_format == "csv":
        filename = f"weekly-report-{class_id}-{week_start.isoformat()}.csv"
        headers["Content-Disposition"] = f'attachment; filename="{filename}"'
        return Response(content=_weekly_csv(report), media_type="text/csv; charset=utf-8",
                        headers=headers)
    return JSONResponse(
        content={
            "schema_version": "1.0",
            "exported_at": iso_utc(),
            "privacy": {
                "k_anonymity": MIN_ROSTER_K,
                "individual_rows_included": not report.suppressed,
                "emails_included": False,
                "qa_text_included": False,
                "suppression_reason": report.reason,
            },
            "report": report.model_dump(mode="json"),
        },
        headers=headers,
    )


@router.get("/classes/{class_id}/export")
def export_class_data(class_id: int, user: dict = Depends(require_teacher),
                      conn: sqlite3.Connection = Depends(get_conn)) -> JSONResponse:
    """班级级数据导出：班级元数据、聚合趋势、目标、通知与问答计数。

    明确不包含学生个人行、邮箱与问答正文。
    """
    cls = _owned_class(conn, user, class_id)
    trends = _trend_weeks(conn, cls, 4)
    goals = _goals_view(conn, cls).goals
    posts = [
        _post_out(row).model_dump(mode="json")
        for row in conn.execute(
            "SELECT * FROM class_posts WHERE class_id = ? ORDER BY id DESC", (class_id,)
        ).fetchall()
    ]
    with conn:
        _audit(conn, cls["tenant_id"], user["id"], "privacy.class_export",
               f"class_id={class_id}")
    return JSONResponse(
        content={
            "schema_version": "1.0",
            "exported_at": iso_utc(),
            "class": {
                "id": cls["id"],
                "name": cls["name"],
                "join_code": cls["join_code"],
                "member_count": _member_count(conn, class_id),
                "created_at": cls["created_at"],
            },
            "aggregates": {
                "weekly_trends": [item.model_dump(mode="json") for item in trends],
                "goals": [item.model_dump(mode="json") for item in goals],
                "qa_counts": _qa_count_map(conn, class_id),
                "posts": posts,
            },
            "privacy": {
                "k_anonymity": MIN_ROSTER_K,
                "student_rows_included": False,
                "emails_included": False,
                "qa_text_included": False,
            },
        },
        headers={"Cache-Control": "no-store"},
    )
