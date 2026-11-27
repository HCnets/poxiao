"""版本化 SQLite 迁移。

设计目标：
- 只使用 ``PRAGMA user_version`` 记录版本，不引入第三方迁移框架；
- 全部迁移均为“只增不删”：CREATE TABLE IF NOT EXISTS / ADD COLUMN；
- 对已经存在但 ``user_version`` 仍为 0 的旧库（v1 基线）自动补登版本，
  不会静默删除任何演示数据；
- 每个版本在一个事务内执行，失败整体回滚。
"""
from __future__ import annotations

import sqlite3
from dataclasses import dataclass
from typing import Callable

LATEST_SCHEMA_VERSION = 3

# ---------------------------------------------------------------------------
# v1：项目最初的表结构（与旧版 db._SCHEMA 完全一致）
# ---------------------------------------------------------------------------

_V1_STATEMENTS: tuple[str, ...] = (
    """
    CREATE TABLE IF NOT EXISTS tenants (
        id INTEGER PRIMARY KEY,
        name TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS users (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER REFERENCES tenants(id) ON DELETE SET NULL,
        role TEXT NOT NULL CHECK (role IN ('teacher', 'student')),
        display_name TEXT NOT NULL,
        email TEXT NOT NULL COLLATE NOCASE UNIQUE,
        password_hash TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS classes (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        teacher_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        name TEXT NOT NULL,
        join_code TEXT NOT NULL UNIQUE,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS class_members (
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        joined_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        PRIMARY KEY (class_id, student_id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS study_events (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        event_date TEXT NOT NULL,
        minutes INTEGER NOT NULL CHECK (minutes >= 0 AND minutes <= 1440),
        cards_reviewed INTEGER NOT NULL CHECK (cards_reviewed >= 0),
        correct_count INTEGER NOT NULL CHECK (correct_count >= 0 AND correct_count <= cards_reviewed),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        UNIQUE (class_id, student_id, event_date)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS audit_log (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER REFERENCES tenants(id) ON DELETE SET NULL,
        actor_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
        action TEXT NOT NULL,
        detail TEXT NOT NULL DEFAULT '',
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS sessions (
        id INTEGER PRIMARY KEY,
        token_hash TEXT NOT NULL UNIQUE,
        user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        expires_at TEXT NOT NULL
    )
    """,
    "CREATE INDEX IF NOT EXISTS idx_users_tenant ON users(tenant_id)",
    "CREATE INDEX IF NOT EXISTS idx_classes_tenant ON classes(tenant_id)",
    "CREATE INDEX IF NOT EXISTS idx_members_student ON class_members(student_id)",
    "CREATE INDEX IF NOT EXISTS idx_events_class_date ON study_events(class_id, event_date)",
    "CREATE INDEX IF NOT EXISTS idx_audit_tenant ON audit_log(tenant_id)",
    "CREATE INDEX IF NOT EXISTS idx_sessions_expiry ON sessions(expires_at)",
)

# ---------------------------------------------------------------------------
# v2：D4 班级共学 / 匿名问答 / 教师运营 / 保留策略
# ---------------------------------------------------------------------------

_V2_STATEMENTS: tuple[str, ...] = (
    """
    CREATE TABLE IF NOT EXISTS class_goals (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        created_by INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        title TEXT NOT NULL,
        goal_type TEXT NOT NULL CHECK (goal_type IN ('minutes', 'tasks')),
        target_value INTEGER NOT NULL CHECK (target_value > 0),
        period_start TEXT NOT NULL,
        period_end TEXT NOT NULL,
        status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'closed')),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS class_goal_optouts (
        goal_id INTEGER NOT NULL REFERENCES class_goals(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        PRIMARY KEY (goal_id, student_id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS qa_questions (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        author_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        alias TEXT NOT NULL,
        body TEXT NOT NULL DEFAULT '',
        status TEXT NOT NULL DEFAULT 'visible' CHECK (status IN ('visible', 'hidden', 'deleted')),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS qa_answers (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        question_id INTEGER NOT NULL REFERENCES qa_questions(id) ON DELETE CASCADE,
        author_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        alias TEXT NOT NULL,
        body TEXT NOT NULL DEFAULT '',
        status TEXT NOT NULL DEFAULT 'visible' CHECK (status IN ('visible', 'hidden', 'deleted')),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS qa_reports (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        reporter_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        target_type TEXT NOT NULL CHECK (target_type IN ('question', 'answer')),
        target_id INTEGER NOT NULL,
        reason TEXT NOT NULL CHECK (reason IN ('spam', 'abuse', 'privacy', 'other')),
        detail TEXT NOT NULL DEFAULT '',
        status TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'resolved')),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        UNIQUE (target_type, target_id, reporter_id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS class_posts (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        teacher_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        kind TEXT NOT NULL CHECK (kind IN ('assignment', 'announcement')),
        title TEXT NOT NULL,
        body TEXT NOT NULL DEFAULT '',
        due_date TEXT,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    "CREATE INDEX IF NOT EXISTS idx_goals_class_period ON class_goals(class_id, period_start)",
    "CREATE INDEX IF NOT EXISTS idx_optouts_student ON class_goal_optouts(student_id)",
    "CREATE INDEX IF NOT EXISTS idx_qa_questions_class ON qa_questions(class_id, status, id)",
    "CREATE INDEX IF NOT EXISTS idx_qa_answers_question ON qa_answers(question_id, status, id)",
    "CREATE INDEX IF NOT EXISTS idx_qa_reports_class ON qa_reports(class_id, status, id)",
    "CREATE INDEX IF NOT EXISTS idx_posts_class ON class_posts(class_id, id)",
)


# ---------------------------------------------------------------------------
# v3：教师任务、学情预警动作、学生薄弱点
# ---------------------------------------------------------------------------

_V3_STATEMENTS: tuple[str, ...] = (
    """
    CREATE TABLE IF NOT EXISTS class_tasks (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        teacher_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        title TEXT NOT NULL,
        description TEXT NOT NULL DEFAULT '',
        task_type TEXT NOT NULL CHECK (task_type IN ('practice', 'wrong', 'focus', 'custom')),
        target_value INTEGER NOT NULL CHECK (target_value > 0),
        target_unit TEXT NOT NULL CHECK (target_unit IN ('questions', 'minutes')),
        deadline TEXT NOT NULL,
        points INTEGER NOT NULL DEFAULT 0 CHECK (points >= 0),
        status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'closed')),
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS class_task_members (
        task_id INTEGER NOT NULL REFERENCES class_tasks(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        joined_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        PRIMARY KEY (task_id, student_id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS class_warning_actions (
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        status TEXT NOT NULL CHECK (status IN ('pending', 'reminded', 'handled', 'none')),
        teacher_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        PRIMARY KEY (class_id, student_id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS student_weak_points (
        id INTEGER PRIMARY KEY,
        tenant_id INTEGER NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
        class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        name TEXT NOT NULL,
        mastery INTEGER NOT NULL DEFAULT 0 CHECK (mastery >= 0 AND mastery <= 100),
        updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
        UNIQUE (class_id, student_id, name)
    )
    """,
    "CREATE INDEX IF NOT EXISTS idx_tasks_class ON class_tasks(class_id, status, deadline)",
    "CREATE INDEX IF NOT EXISTS idx_task_members_student ON class_task_members(student_id)",
    "CREATE INDEX IF NOT EXISTS idx_warning_actions_class ON class_warning_actions(class_id, status)",
    "CREATE INDEX IF NOT EXISTS idx_weak_points_student ON student_weak_points(class_id, student_id)",
)


def _table_columns(conn: sqlite3.Connection, table: str) -> set[str]:
    return {row[1] for row in conn.execute(f"PRAGMA table_info({table})").fetchall()}


def _apply_v1(conn: sqlite3.Connection) -> None:
    for statement in _V1_STATEMENTS:
        conn.execute(statement)


def _apply_v2(conn: sqlite3.Connection) -> None:
    for statement in _V2_STATEMENTS:
        conn.execute(statement)
    # ALTER TABLE ADD COLUMN 不支持 IF NOT EXISTS；先探测，避免手工升级过的库报错。
    if "retention_days" not in _table_columns(conn, "tenants"):
        conn.execute(
            "ALTER TABLE tenants ADD COLUMN retention_days INTEGER NOT NULL DEFAULT 365"
        )


def _apply_v3(conn: sqlite3.Connection) -> None:
    for statement in _V3_STATEMENTS:
        conn.execute(statement)


@dataclass(frozen=True)
class Migration:
    version: int
    description: str
    apply: Callable[[sqlite3.Connection], None]


MIGRATIONS: tuple[Migration, ...] = (
    Migration(1, "base schema: tenants/users/classes/members/events/audit/sessions", _apply_v1),
    Migration(2, "d4: co-study goals, anonymous qa, class posts, retention", _apply_v2),
    Migration(3, "teacher tasks, warning actions, student weak points", _apply_v3),
)


def current_version(conn: sqlite3.Connection) -> int:
    return int(conn.execute("PRAGMA user_version").fetchone()[0])


def migrate(conn: sqlite3.Connection, target: int | None = None) -> int:
    """把数据库升级到 ``target``（默认最新）并返回最终版本。

    迁移只做增量变更；若目标版本低于当前版本会直接报错，避免误降级清库。
    """
    target = LATEST_SCHEMA_VERSION if target is None else target
    if target < 0 or target > LATEST_SCHEMA_VERSION:
        raise ValueError(f"不支持的数据库目标版本：{target}")
    version = current_version(conn)
    if version > target:
        raise RuntimeError(
            f"数据库版本 {version} 高于程序目标 {target}，请升级后端而不是降级数据库"
        )
    if conn.in_transaction:
        conn.commit()

    for migration in MIGRATIONS:
        if not version < migration.version <= target:
            continue
        conn.execute("BEGIN IMMEDIATE")
        try:
            migration.apply(conn)
            conn.execute(f"PRAGMA user_version = {migration.version}")
            conn.commit()
        except Exception:
            conn.rollback()
            raise
        version = migration.version
    return version
