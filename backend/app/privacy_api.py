"""隐私与合规路由：保留策略、自助导出、账号/班级删除、审计查询。"""
from __future__ import annotations

import re
import sqlite3

from fastapi import APIRouter, Depends, HTTPException, Query, status
from fastapi.responses import JSONResponse

from .api import _audit, _owned_class
from .classroom_api import _delete_reports_for_targets, _member_count
from .db import DEFAULT_RETENTION_DAYS, get_conn
from .privacy_schemas import (
    AuditEntryOut,
    AuditListOut,
    DeleteAccountIn,
    DeleteClassIn,
    DeleteResultOut,
    PrivacyPolicyOut,
    RetentionUpdateIn,
)
from .security import CurrentUser, iso_utc, require_teacher, verify_password

router = APIRouter(prefix="/api")

_EMAIL_RE = re.compile(r"[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}")


def _redact(text: str) -> str:
    """审计详情兜底脱敏：任何邮箱形态都替换掉。"""
    return _EMAIL_RE.sub("[已脱敏]", text or "")


def _retention_days(conn: sqlite3.Connection, tenant_id: int | None) -> int:
    if tenant_id is None:
        return DEFAULT_RETENTION_DAYS
    row = conn.execute(
        "SELECT retention_days FROM tenants WHERE id = ?", (tenant_id,)
    ).fetchone()
    if row is None or row["retention_days"] is None:
        return DEFAULT_RETENTION_DAYS
    return int(row["retention_days"])


def _policy(conn: sqlite3.Connection, user: dict) -> PrivacyPolicyOut:
    return PrivacyPolicyOut(retention_days=_retention_days(conn, user["tenant_id"]))


@router.get("/privacy/policy", response_model=PrivacyPolicyOut)
def privacy_policy(user: CurrentUser,
                   conn: sqlite3.Connection = Depends(get_conn)) -> PrivacyPolicyOut:
    """当前租户的保留策略与合规能力说明（不含邮箱）。"""
    return _policy(conn, user)


@router.post("/privacy/retention", response_model=PrivacyPolicyOut)
def update_retention(payload: RetentionUpdateIn, user: dict = Depends(require_teacher),
                     conn: sqlite3.Connection = Depends(get_conn)) -> PrivacyPolicyOut:
    """教师调整本租户学习汇总保留天数（7-3650）。"""
    if user["tenant_id"] is None:
        raise HTTPException(status_code=400, detail="教师账号缺少所属空间")
    old = _retention_days(conn, user["tenant_id"])
    with conn:
        conn.execute(
            "UPDATE tenants SET retention_days = ? WHERE id = ?",
            (payload.retention_days, user["tenant_id"]),
        )
        _audit(conn, user["tenant_id"], user["id"], "privacy.retention",
               f"old_days={old};new_days={payload.retention_days}")
    return _policy(conn, user)


def _own_qa_export(conn: sqlite3.Connection, user: dict) -> dict:
    questions = [
        {
            "id": row["id"],
            "class_id": row["class_id"],
            "body": row["body"],
            "status": row["status"],
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            "SELECT id, class_id, body, status, created_at FROM qa_questions "
            "WHERE author_id = ? ORDER BY id",
            (user["id"],),
        )
    ]
    answers = [
        {
            "id": row["id"],
            "class_id": row["class_id"],
            "question_id": row["question_id"],
            "body": row["body"],
            "status": row["status"],
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            "SELECT id, class_id, question_id, body, status, created_at FROM qa_answers "
            "WHERE author_id = ? ORDER BY id",
            (user["id"],),
        )
    ]
    reports = [
        {
            "target_type": row["target_type"],
            "target_id": row["target_id"],
            "reason": row["reason"],
            "status": row["status"],
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            "SELECT target_type, target_id, reason, status, created_at FROM qa_reports "
            "WHERE reporter_id = ? ORDER BY id",
            (user["id"],),
        )
    ]
    return {"questions": questions, "answers": answers, "reports": reports}


def _student_export(conn: sqlite3.Connection, user: dict) -> dict:
    memberships = [
        {
            "class_id": row["class_id"],
            "class_name": row["class_name"],
            "joined_at": row["joined_at"],
        }
        for row in conn.execute(
            """
            SELECT m.class_id, c.name AS class_name, m.joined_at
            FROM class_members m JOIN classes c ON c.id = m.class_id
            WHERE m.student_id = ? ORDER BY m.class_id
            """,
            (user["id"],),
        )
    ]
    events = [
        {
            "class_id": row["class_id"],
            "event_date": row["event_date"],
            "minutes": row["minutes"],
            "cards_reviewed": row["cards_reviewed"],
            "correct_count": row["correct_count"],
        }
        for row in conn.execute(
            """
            SELECT class_id, event_date, minutes, cards_reviewed, correct_count
            FROM study_events WHERE student_id = ? ORDER BY event_date, class_id
            """,
            (user["id"],),
        )
    ]
    optouts = [
        {
            "goal_id": row["goal_id"],
            "class_id": row["class_id"],
            "title": row["title"],
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            """
            SELECT o.goal_id, g.class_id, g.title, o.created_at
            FROM class_goal_optouts o JOIN class_goals g ON g.id = o.goal_id
            WHERE o.student_id = ? ORDER BY o.goal_id
            """,
            (user["id"],),
        )
    ]
    return {
        "memberships": memberships,
        "study_events": events,
        "co_study_optouts": optouts,
        "anonymous_qa": _own_qa_export(conn, user),
    }


def _teacher_export(conn: sqlite3.Connection, user: dict) -> dict:
    classes = [
        {
            "id": row["id"],
            "name": row["name"],
            "join_code": row["join_code"],
            "member_count": _member_count(conn, row["id"]),
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            "SELECT id, name, join_code, created_at FROM classes "
            "WHERE teacher_id = ? AND tenant_id = ? ORDER BY id",
            (user["id"], user["tenant_id"]),
        )
    ]
    posts = [
        {
            "id": row["id"],
            "class_id": row["class_id"],
            "kind": row["kind"],
            "title": row["title"],
            "body": row["body"],
            "due_date": row["due_date"],
            "created_at": row["created_at"],
        }
        for row in conn.execute(
            "SELECT id, class_id, kind, title, body, due_date, created_at "
            "FROM class_posts WHERE teacher_id = ? ORDER BY id",
            (user["id"],),
        )
    ]
    goals = [
        {
            "id": row["id"],
            "class_id": row["class_id"],
            "title": row["title"],
            "goal_type": row["goal_type"],
            "target_value": row["target_value"],
            "period_start": row["period_start"],
            "period_end": row["period_end"],
            "status": row["status"],
        }
        for row in conn.execute(
            "SELECT id, class_id, title, goal_type, target_value, period_start, "
            "period_end, status FROM class_goals WHERE created_by = ? ORDER BY id",
            (user["id"],),
        )
    ]
    return {"classes": classes, "class_posts": posts, "co_study_goals": goals}


@router.get("/privacy/export")
def export_own_data(user: CurrentUser,
                    conn: sqlite3.Connection = Depends(get_conn)) -> JSONResponse:
    """账号自助数据导出（JSON）。不包含邮箱，不包含其他学生的任何数据。"""
    account = {
        "id": user["id"],
        "role": user["role"],
        "display_name": user["display_name"],
        "tenant_id": user["tenant_id"],
        "tenant_name": user["tenant_name"],
        "created_at": user["created_at"],
    }
    payload: dict = {
        "schema_version": "1.0",
        "exported_at": iso_utc(),
        "account": account,
        "retention_days": _retention_days(conn, user["tenant_id"]),
        "privacy": {
            "emails_included": False,
            "notes_included": False,
            "other_students_included": False,
        },
    }
    payload.update(
        _teacher_export(conn, user) if user["role"] == "teacher"
        else _student_export(conn, user)
    )
    with conn:
        _audit(conn, user["tenant_id"], user["id"], "privacy.self_export")
    return JSONResponse(content=payload, headers={"Cache-Control": "no-store"})


def _count_student_data(conn: sqlite3.Connection, user: dict, tenant_id: int | None) -> dict[str, int]:
    counts = {
        "memberships": int(conn.execute(
            "SELECT COUNT(*) FROM class_members WHERE student_id = ?", (user["id"],)
        ).fetchone()[0]),
        "study_events": int(conn.execute(
            "SELECT COUNT(*) FROM study_events WHERE student_id = ?", (user["id"],)
        ).fetchone()[0]),
        "qa_questions": int(conn.execute(
            "SELECT COUNT(*) FROM qa_questions WHERE author_id = ?", (user["id"],)
        ).fetchone()[0]),
        "qa_answers": int(conn.execute(
            "SELECT COUNT(*) FROM qa_answers WHERE author_id = ?", (user["id"],)
        ).fetchone()[0]),
        "goal_optouts": int(conn.execute(
            "SELECT COUNT(*) FROM class_goal_optouts WHERE student_id = ?", (user["id"],)
        ).fetchone()[0]),
    }
    return counts


def _count_teacher_data(conn: sqlite3.Connection, user: dict) -> dict[str, int]:
    class_ids = [row["id"] for row in conn.execute(
        "SELECT id FROM classes WHERE teacher_id = ?", (user["id"],)
    ).fetchall()]
    counts = {
        "classes": len(class_ids),
        "class_members": 0,
        "study_events": 0,
        "class_posts": 0,
        "qa_questions": 0,
        "qa_answers": 0,
    }
    if class_ids:
        marks = ",".join("?" for _ in class_ids)
        counts["class_members"] = int(conn.execute(
            f"SELECT COUNT(*) FROM class_members WHERE class_id IN ({marks})",
            tuple(class_ids),
        ).fetchone()[0])
        counts["study_events"] = int(conn.execute(
            f"SELECT COUNT(*) FROM study_events WHERE class_id IN ({marks})",
            tuple(class_ids),
        ).fetchone()[0])
        counts["class_posts"] = int(conn.execute(
            f"SELECT COUNT(*) FROM class_posts WHERE class_id IN ({marks})",
            tuple(class_ids),
        ).fetchone()[0])
        counts["qa_questions"] = int(conn.execute(
            f"SELECT COUNT(*) FROM qa_questions WHERE class_id IN ({marks})",
            tuple(class_ids),
        ).fetchone()[0])
        counts["qa_answers"] = int(conn.execute(
            f"SELECT COUNT(*) FROM qa_answers WHERE class_id IN ({marks})",
            tuple(class_ids),
        ).fetchone()[0])
    return counts


@router.post("/privacy/delete-account", response_model=DeleteResultOut)
def delete_account(payload: DeleteAccountIn, user: CurrentUser,
                   conn: sqlite3.Connection = Depends(get_conn)) -> DeleteResultOut:
    """删除当前账号及其产生的数据；需要密码 + 输入 DELETE 二次确认。"""
    if payload.confirm != "DELETE":
        raise HTTPException(status_code=400, detail="请输入 DELETE 以确认删除账号")
    row = conn.execute("SELECT password_hash FROM users WHERE id = ?", (user["id"],)).fetchone()
    if row is None or not verify_password(payload.password, row["password_hash"]):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="密码错误")

    if user["role"] == "teacher":
        counts = _count_teacher_data(conn, user)
    else:
        counts = _count_student_data(conn, user, user["tenant_id"])

    with conn:
        if user["role"] == "student":
            question_ids = [r["id"] for r in conn.execute(
                "SELECT id FROM qa_questions WHERE author_id = ?", (user["id"],)
            ).fetchall()]
            answer_ids = [r["id"] for r in conn.execute(
                "SELECT id FROM qa_answers WHERE author_id = ?", (user["id"],)
            ).fetchall()]
            for class_row in conn.execute(
                "SELECT DISTINCT class_id FROM qa_questions WHERE author_id = ? "
                "UNION SELECT DISTINCT class_id FROM qa_answers WHERE author_id = ?",
                (user["id"], user["id"]),
            ).fetchall():
                _delete_reports_for_targets(conn, class_row["class_id"],
                                            question_ids, answer_ids)
            conn.execute("DELETE FROM qa_answers WHERE author_id = ?", (user["id"],))
            conn.execute("DELETE FROM qa_questions WHERE author_id = ?", (user["id"],))
            conn.execute("DELETE FROM qa_reports WHERE reporter_id = ?", (user["id"],))
            conn.execute("DELETE FROM class_goal_optouts WHERE student_id = ?", (user["id"],))
            conn.execute("DELETE FROM study_events WHERE student_id = ?", (user["id"],))
            conn.execute("DELETE FROM class_members WHERE student_id = ?", (user["id"],))
        counts["sessions"] = int(conn.execute(
            "SELECT COUNT(*) FROM sessions WHERE user_id = ?", (user["id"],)
        ).fetchone()[0])
        _audit(conn, user["tenant_id"], user["id"], "privacy.delete_account",
               f"role={user['role']};" + ";".join(f"{k}={v}" for k, v in sorted(counts.items())))
        conn.execute("DELETE FROM sessions WHERE user_id = ?", (user["id"],))
        conn.execute("DELETE FROM users WHERE id = ?", (user["id"],))

    return DeleteResultOut(deleted=True, target="account", counts=counts)


@router.post("/classes/{class_id}/delete", response_model=DeleteResultOut)
def delete_class(class_id: int, payload: DeleteClassIn,
                 user: dict = Depends(require_teacher),
                 conn: sqlite3.Connection = Depends(get_conn)) -> DeleteResultOut:
    """删除班级及其全部数据；需要输入 DELETE 二次确认，操作写入审计日志。"""
    if payload.confirm != "DELETE":
        raise HTTPException(status_code=400, detail="请输入 DELETE 以确认删除班级")
    cls = _owned_class(conn, user, class_id)
    counts = {
        "class_members": _member_count(conn, class_id),
        "study_events": int(conn.execute(
            "SELECT COUNT(*) FROM study_events WHERE class_id = ?", (class_id,)
        ).fetchone()[0]),
        "class_goals": int(conn.execute(
            "SELECT COUNT(*) FROM class_goals WHERE class_id = ?", (class_id,)
        ).fetchone()[0]),
        "class_posts": int(conn.execute(
            "SELECT COUNT(*) FROM class_posts WHERE class_id = ?", (class_id,)
        ).fetchone()[0]),
        "qa_questions": int(conn.execute(
            "SELECT COUNT(*) FROM qa_questions WHERE class_id = ?", (class_id,)
        ).fetchone()[0]),
        "qa_answers": int(conn.execute(
            "SELECT COUNT(*) FROM qa_answers WHERE class_id = ?", (class_id,)
        ).fetchone()[0]),
    }
    with conn:
        _audit(conn, cls["tenant_id"], user["id"], "privacy.delete_class",
               f"class_id={class_id};" + ";".join(f"{k}={v}" for k, v in sorted(counts.items())))
        conn.execute("DELETE FROM classes WHERE id = ?", (class_id,))
    return DeleteResultOut(deleted=True, target="class", counts=counts)


@router.get("/audit", response_model=AuditListOut)
def audit_log(limit: int = Query(100, ge=1, le=500),
              action_prefix: str | None = Query(None, max_length=60),
              user: dict = Depends(require_teacher),
              conn: sqlite3.Connection = Depends(get_conn)) -> AuditListOut:
    """本租户敏感操作审计（教师可见）；不返回操作者邮箱或内容正文。"""
    params: list[object] = [user["tenant_id"]]
    sql = ("SELECT id, action, detail, created_at FROM audit_log "
           "WHERE tenant_id = ?")
    if action_prefix:
        sql += " AND action LIKE ?"
        params.append(action_prefix + "%")
    sql += " ORDER BY id DESC LIMIT ?"
    params.append(limit)
    rows = conn.execute(sql, tuple(params)).fetchall()
    return AuditListOut(
        entries=[
            AuditEntryOut(
                id=row["id"], action=row["action"], detail=_redact(row["detail"]),
                created_at=row["created_at"],
            )
            for row in rows
        ],
        limit=limit,
    )
