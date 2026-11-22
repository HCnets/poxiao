"""全部业务路由：认证、班级、学习事件与周报。"""
from __future__ import annotations

import secrets
import sqlite3
from datetime import date, timedelta

from fastapi import APIRouter, Depends, HTTPException, Query, status

from .classroom_schemas import JoinOut
from .db import get_conn
from .schemas import (
    BatchOut,
    ClassCreateIn,
    ClassOut,
    DailyPoint,
    EventBatchIn,
    JoinIn,
    LoginIn,
    RegisterIn,
    RosterStudent,
    StudentReportRow,
    TokenOut,
    UserOut,
    WeeklyReportOut,
)
from .security import (
    DUMMY_PASSWORD_HASH,
    CurrentUser,
    hash_password,
    iso_utc,
    new_token,
    require_student,
    require_teacher,
    session_expiry,
    verify_password,
)

router = APIRouter(prefix="/api")

MIN_ROSTER_K = 5
SUPPRESSION_REASON = "少于 5 人，按隐私规则不展示个人明细"
JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def _audit(conn: sqlite3.Connection, tenant_id: int | None, actor_id: int | None,
           action: str, detail: str = "") -> None:
    """写入审计日志；只记录动作与内部 ID，不记录密码、邮箱或学习内容。"""
    conn.execute(
        "INSERT INTO audit_log (tenant_id, actor_id, action, detail) VALUES (?, ?, ?, ?)",
        (tenant_id, actor_id, action, detail),
    )


def _user_payload(conn: sqlite3.Connection, user_id: int) -> dict:
    row = conn.execute(
        """
        SELECT u.id, u.email, u.role, u.display_name, u.tenant_id,
               t.name AS tenant_name, u.created_at
        FROM users u LEFT JOIN tenants t ON t.id = u.tenant_id
        WHERE u.id = ?
        """,
        (user_id,),
    ).fetchone()
    if row is None:  # 正常流程不会发生，防御性处理
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户不存在")
    return dict(row)


def _issue_session(conn: sqlite3.Connection, user_id: int) -> tuple[str, str]:
    token, fingerprint = new_token()
    expires_at = session_expiry()
    conn.execute("DELETE FROM sessions WHERE expires_at <= ?", (iso_utc(),))
    conn.execute(
        "INSERT INTO sessions (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
        (fingerprint, user_id, expires_at),
    )
    return token, expires_at


# ---------------------------------------------------------------------------
# 认证
# ---------------------------------------------------------------------------


@router.post("/auth/register", response_model=TokenOut, status_code=status.HTTP_201_CREATED)
def register(payload: RegisterIn, conn: sqlite3.Connection = Depends(get_conn)) -> TokenOut:
    """注册教师或学生。教师注册时自动创建租户；学生租户在首次加入班级时绑定。"""
    if payload.role == "student" and payload.tenant_name:
        raise HTTPException(status_code=400, detail="学生账号请在加入班级时确定所属空间")
    if conn.execute("SELECT 1 FROM users WHERE email = ?", (payload.email,)).fetchone():
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="该邮箱已注册")

    password_hash = hash_password(payload.password)
    try:
        with conn:
            if payload.role == "teacher":
                tenant_name = payload.tenant_name or f"{payload.display_name}的班级空间"
                tenant_id = conn.execute(
                    "INSERT INTO tenants (name) VALUES (?)", (tenant_name,)
                ).lastrowid
            else:
                tenant_id = None
            user_id = conn.execute(
                """
                INSERT INTO users (tenant_id, role, display_name, email, password_hash)
                VALUES (?, ?, ?, ?, ?)
                """,
                (tenant_id, payload.role, payload.display_name, payload.email, password_hash),
            ).lastrowid
            _audit(conn, tenant_id, user_id, "user.register", f"role={payload.role}")
            token, expires_at = _issue_session(conn, user_id)
    except sqlite3.IntegrityError:
        # 并发注册同一邮箱时由唯一约束兜底，返回与预检查一致的信息。
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="该邮箱已注册")

    return TokenOut(
        token=token,
        expires_at=expires_at,
        user=UserOut(**_user_payload(conn, user_id)),
    )


@router.post("/auth/login", response_model=TokenOut)
def login(payload: LoginIn, conn: sqlite3.Connection = Depends(get_conn)) -> TokenOut:
    """邮箱 + 密码登录，返回不透明 Bearer 令牌。"""
    row = conn.execute("SELECT * FROM users WHERE email = ?", (payload.email,)).fetchone()
    valid = verify_password(payload.password, row["password_hash"] if row else DUMMY_PASSWORD_HASH)
    if row is None or not valid:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="邮箱或密码错误")

    with conn:
        token, expires_at = _issue_session(conn, row["id"])
        _audit(conn, row["tenant_id"], row["id"], "auth.login")
    return TokenOut(
        token=token,
        expires_at=expires_at,
        user=UserOut(**_user_payload(conn, row["id"])),
    )


@router.get("/me", response_model=UserOut)
def me(user: CurrentUser, conn: sqlite3.Connection = Depends(get_conn)) -> UserOut:
    return UserOut(**_user_payload(conn, user["id"]))


# ---------------------------------------------------------------------------
# 班级
# ---------------------------------------------------------------------------


def _new_join_code() -> str:
    return "".join(secrets.choice(JOIN_CODE_ALPHABET) for _ in range(6))


def _class_out(conn: sqlite3.Connection, row: sqlite3.Row, *, include_code: bool) -> ClassOut:
    member_count = conn.execute(
        "SELECT COUNT(*) FROM class_members WHERE class_id = ?", (row["id"],)
    ).fetchone()[0]
    teacher = conn.execute(
        "SELECT display_name FROM users WHERE id = ?", (row["teacher_id"],)
    ).fetchone()
    return ClassOut(
        id=row["id"],
        name=row["name"],
        join_code=row["join_code"] if include_code else None,
        member_count=member_count,
        teacher_name=teacher["display_name"] if teacher else None,
        created_at=row["created_at"],
    )


@router.post("/classes", response_model=ClassOut, status_code=status.HTTP_201_CREATED)
def create_class(payload: ClassCreateIn, user: dict = Depends(require_teacher),
                 conn: sqlite3.Connection = Depends(get_conn)) -> ClassOut:
    """教师创建班级并生成 6 位大写加入码。"""
    if user["tenant_id"] is None:
        raise HTTPException(status_code=400, detail="教师账号缺少所属空间")

    class_id: int | None = None
    for _ in range(20):
        code = _new_join_code()
        try:
            with conn:
                class_id = conn.execute(
                    "INSERT INTO classes (tenant_id, teacher_id, name, join_code) VALUES (?, ?, ?, ?)",
                    (user["tenant_id"], user["id"], payload.name, code),
                ).lastrowid
                _audit(conn, user["tenant_id"], user["id"], "class.create", f"class_id={class_id}")
            break
        except sqlite3.IntegrityError:
            continue  # 加入码碰撞，重新生成
    if class_id is None:
        raise HTTPException(status_code=500, detail="加入码生成失败，请重试")

    row = conn.execute("SELECT * FROM classes WHERE id = ?", (class_id,)).fetchone()
    return _class_out(conn, row, include_code=True)


@router.get("/classes", response_model=list[ClassOut])
def list_classes(user: CurrentUser, conn: sqlite3.Connection = Depends(get_conn)) -> list[ClassOut]:
    """按角色返回可见班级：教师只看自己创建的班级，学生只看自己加入的班级。"""
    if user["role"] == "teacher":
        rows = conn.execute(
            """
            SELECT c.*, (SELECT COUNT(*) FROM class_members m WHERE m.class_id = c.id) AS member_count,
                   u.display_name AS teacher_name
            FROM classes c JOIN users u ON u.id = c.teacher_id
            WHERE c.tenant_id = ? AND c.teacher_id = ?
            ORDER BY c.id
            """,
            (user["tenant_id"], user["id"]),
        ).fetchall()
        return [
            ClassOut(
                id=r["id"], name=r["name"], join_code=r["join_code"],
                member_count=r["member_count"], teacher_name=r["teacher_name"],
                created_at=r["created_at"],
            )
            for r in rows
        ]

    if user["tenant_id"] is None:
        return []
    rows = conn.execute(
        """
        SELECT c.*, u.display_name AS teacher_name,
               (SELECT COUNT(*) FROM class_members m2 WHERE m2.class_id = c.id) AS member_count
        FROM classes c
        JOIN class_members m ON m.class_id = c.id
        JOIN users u ON u.id = c.teacher_id
        WHERE m.student_id = ? AND c.tenant_id = ?
        ORDER BY c.id
        """,
        (user["id"], user["tenant_id"]),
    ).fetchall()
    return [
        ClassOut(
            id=r["id"], name=r["name"], join_code=None,
            member_count=r["member_count"], teacher_name=r["teacher_name"],
            created_at=r["created_at"],
        )
        for r in rows
    ]


@router.post("/classes/join", response_model=JoinOut)
def join_class(payload: JoinIn, user: dict = Depends(require_student),
               conn: sqlite3.Connection = Depends(get_conn)) -> JoinOut:
    """学生凭加入码入班；首次入班时绑定租户，跨租户加入会被拒绝。

    幂等：重复提交同一加入码不会报错、不会重复写成员关系，返回
    ``already_member=true``；审计日志记录首次加入与幂等命中两种动作。
    """
    cls = conn.execute("SELECT * FROM classes WHERE join_code = ?", (payload.join_code,)).fetchone()
    if cls is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="加入码无效")
    rebind = user["tenant_id"] != cls["tenant_id"]
    if rebind and user["tenant_id"] is not None:
        # 已有班级归属时禁止跨租户；退光所有班级后允许绑定到新租户。
        has_membership = conn.execute(
            "SELECT 1 FROM class_members WHERE student_id = ? LIMIT 1", (user["id"],)
        ).fetchone()
        if has_membership is not None:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="加入码无效")

    already_member = conn.execute(
        "SELECT 1 FROM class_members WHERE class_id = ? AND student_id = ?",
        (cls["id"], user["id"]),
    ).fetchone() is not None
    tenant_bound = rebind

    with conn:
        if rebind:
            conn.execute("UPDATE users SET tenant_id = ? WHERE id = ?", (cls["tenant_id"], user["id"]))
        conn.execute(
            "INSERT OR IGNORE INTO class_members (class_id, student_id) VALUES (?, ?)",
            (cls["id"], user["id"]),
        )
        _audit(
            conn, cls["tenant_id"], user["id"],
            "class.join.idempotent" if already_member else "class.join",
            f"class_id={cls['id']}",
        )

    payload_out = _class_out(conn, cls, include_code=False)
    return JoinOut(
        **payload_out.model_dump(),
        already_member=already_member,
        tenant_bound=tenant_bound,
    )


def _owned_class(conn: sqlite3.Connection, user: dict, class_id: int) -> sqlite3.Row:
    """只允许本租户、本人的班级；其他情况统一 404，避免泄露班级是否存在。"""
    row = conn.execute(
        "SELECT * FROM classes WHERE id = ? AND tenant_id = ? AND teacher_id = ?",
        (class_id, user["tenant_id"], user["id"]),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="班级不存在或无权访问")
    return row


@router.get("/classes/{class_id}/roster", response_model=list[RosterStudent])
def roster(class_id: int, user: dict = Depends(require_teacher),
           conn: sqlite3.Connection = Depends(get_conn)) -> list[RosterStudent]:
    """班级名册：学生姓名 + 累计时长，绝不返回邮箱或任何学习内容。"""
    cls = _owned_class(conn, user, class_id)
    rows = conn.execute(
        """
        SELECT u.id AS student_id, u.display_name,
               COALESCE(SUM(e.minutes), 0) AS total_minutes,
               COUNT(DISTINCT e.event_date) AS active_days,
               MAX(e.event_date) AS last_active
        FROM class_members m
        JOIN users u ON u.id = m.student_id
        LEFT JOIN study_events e
               ON e.class_id = m.class_id AND e.student_id = m.student_id AND e.tenant_id = ?
        WHERE m.class_id = ?
        GROUP BY u.id, u.display_name
        ORDER BY total_minutes DESC, u.display_name ASC
        """,
        (cls["tenant_id"], class_id),
    ).fetchall()
    return [
        RosterStudent(
            student_id=r["student_id"], display_name=r["display_name"],
            total_minutes=r["total_minutes"], active_days=r["active_days"],
            last_active=r["last_active"],
        )
        for r in rows
    ]


# ---------------------------------------------------------------------------
# 学习事件
# ---------------------------------------------------------------------------


@router.post("/events/batch", response_model=BatchOut)
def ingest_events(payload: EventBatchIn, user: dict = Depends(require_student),
                  conn: sqlite3.Connection = Depends(get_conn)) -> BatchOut:
    """学生批量上报每日聚合。服务端重算租户与班级成员关系，同班同人同日幂等 upsert。"""
    if user["tenant_id"] is None:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="尚未加入班级")

    class_ids = sorted({item.class_id for item in payload.events})
    placeholders = ",".join("?" for _ in class_ids)
    rows = conn.execute(
        f"""
        SELECT c.id, c.tenant_id
        FROM class_members m JOIN classes c ON c.id = m.class_id
        WHERE m.student_id = ? AND c.id IN ({placeholders})
        """,
        (user["id"], *class_ids),
    ).fetchall()
    allowed = {r["id"]: r["tenant_id"] for r in rows}
    if len(allowed) != len(class_ids) or any(t != user["tenant_id"] for t in allowed.values()):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN,
                            detail="包含未加入的班级，已拒绝整批数据")

    horizon = date.today() + timedelta(days=1)
    if any(item.event_date > horizon or item.event_date < date(2000, 1, 1)
           for item in payload.events):
        raise HTTPException(status_code=422, detail="event_date 超出允许范围")

    with conn:
        for item in payload.events:
            conn.execute(
                """
                INSERT INTO study_events
                    (tenant_id, class_id, student_id, event_date, minutes, cards_reviewed, correct_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (class_id, student_id, event_date) DO UPDATE SET
                    tenant_id = excluded.tenant_id,
                    minutes = excluded.minutes,
                    cards_reviewed = excluded.cards_reviewed,
                    correct_count = excluded.correct_count
                """,
                (user["tenant_id"], item.class_id, user["id"], item.event_date.isoformat(),
                 item.minutes, item.cards_reviewed, item.correct_count),
            )
        _audit(conn, user["tenant_id"], user["id"], "events.batch",
               f"count={len(payload.events)}")
    return BatchOut(accepted=len(payload.events))


# ---------------------------------------------------------------------------
# 周报
# ---------------------------------------------------------------------------


@router.get("/classes/{class_id}/weekly-report", response_model=WeeklyReportOut)
def weekly_report(
    class_id: int,
    week_start: date = Query(..., description="统计起始日，YYYY-MM-DD；返回其后 7 天"),
    user: dict = Depends(require_teacher),
    conn: sqlite3.Connection = Depends(get_conn),
) -> WeeklyReportOut:
    """班级周报。班级人数少于 5 人时只返回聚合值，个人明细置空。"""
    cls = _owned_class(conn, user, class_id)
    return build_weekly_report(conn, cls, week_start)


def build_weekly_report(conn: sqlite3.Connection, cls: sqlite3.Row,
                        week_start: date) -> WeeklyReportOut:
    """周报聚合的唯一实现；路由与 JSON/CSV 导出共用，避免口径漂移。"""
    class_id = cls["id"]
    tenant_id = cls["tenant_id"]
    week_end = week_start + timedelta(days=6)
    start_s, end_s = week_start.isoformat(), week_end.isoformat()

    total_students = conn.execute(
        """
        SELECT COUNT(*) FROM class_members m JOIN classes c ON c.id = m.class_id
        WHERE m.class_id = ? AND c.tenant_id = ?
        """,
        (class_id, tenant_id),
    ).fetchone()[0]

    aggregate = conn.execute(
        """
        SELECT COUNT(DISTINCT student_id) AS active_students,
               COALESCE(SUM(minutes), 0) AS total_minutes,
               COALESCE(SUM(cards_reviewed), 0) AS cards_reviewed,
               COALESCE(SUM(correct_count), 0) AS correct_count
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        """,
        (class_id, tenant_id, start_s, end_s),
    ).fetchone()

    daily_rows = conn.execute(
        """
        SELECT event_date, SUM(minutes) AS minutes, COUNT(DISTINCT student_id) AS active_students
        FROM study_events
        WHERE class_id = ? AND tenant_id = ? AND event_date BETWEEN ? AND ?
        GROUP BY event_date
        """,
        (class_id, tenant_id, start_s, end_s),
    ).fetchall()
    daily_map = {r["event_date"]: r for r in daily_rows}
    daily = []
    for offset in range(7):
        day = week_start + timedelta(days=offset)
        point = daily_map.get(day.isoformat())
        daily.append(DailyPoint(
            date=day,
            minutes=point["minutes"] if point else 0,
            active_students=point["active_students"] if point else 0,
        ))

    total_minutes = aggregate["total_minutes"]
    active_students = aggregate["active_students"]
    cards = aggregate["cards_reviewed"]
    correct = aggregate["correct_count"]

    suppressed = total_students < MIN_ROSTER_K
    students: list[StudentReportRow] = []
    if not suppressed:
        rows = conn.execute(
            """
            SELECT u.id AS student_id, u.display_name,
                   COALESCE(SUM(e.minutes), 0) AS minutes,
                   COALESCE(SUM(e.cards_reviewed), 0) AS cards_reviewed,
                   COALESCE(SUM(e.correct_count), 0) AS correct_count,
                   COUNT(DISTINCT e.event_date) AS active_days
            FROM class_members m
            JOIN users u ON u.id = m.student_id
            LEFT JOIN study_events e
                   ON e.class_id = m.class_id AND e.student_id = m.student_id
                  AND e.tenant_id = ? AND e.event_date BETWEEN ? AND ?
            WHERE m.class_id = ?
            GROUP BY u.id, u.display_name
            ORDER BY minutes DESC, u.display_name ASC
            """,
            (tenant_id, start_s, end_s, class_id),
        ).fetchall()
        students = [
            StudentReportRow(
                student_id=r["student_id"], display_name=r["display_name"],
                minutes=r["minutes"], cards_reviewed=r["cards_reviewed"],
                correct_count=r["correct_count"],
                accuracy=round(r["correct_count"] / r["cards_reviewed"], 4)
                if r["cards_reviewed"] else 0.0,
                active_days=r["active_days"],
            )
            for r in rows
        ]

    return WeeklyReportOut(
        class_id=class_id,
        class_name=cls["name"],
        week_start=week_start,
        week_end=week_end,
        total_students=total_students,
        active_students=active_students,
        total_minutes=total_minutes,
        avg_minutes_per_active_student=round(total_minutes / active_students, 1)
        if active_students else 0.0,
        cards_reviewed=cards,
        correct_count=correct,
        review_accuracy=round(correct / cards, 4) if cards else 0.0,
        daily=daily,
        students=students,
        suppressed=suppressed,
        reason=SUPPRESSION_REASON if suppressed else None,
    )
