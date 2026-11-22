"""生成演示数据：1 个租户、2 位教师、1 个 12 人班级、30 天学习汇总。

用法（在 backend 目录下）::

    python demo_seed.py            # 首次生成；已存在则只打印账号信息
    python demo_seed.py --reset    # 清空数据库后重建（仅用于演示环境）
"""
from __future__ import annotations

import argparse
import os
import random
import secrets
import sys
from datetime import date, timedelta
from pathlib import Path

from app.db import DEFAULT_DB_PATH, connect, init_db
from app.security import hash_password, iso_utc

TENANT_NAME = "南工破晓演示学校"
TEACHER_PASSWORD = "Teacher#2026"
STUDENT_PASSWORD = "Student#2026"
CLASS_NAME = "高一(3)班 · 算法与思维"
PREFERRED_JOIN_CODE = "PX2026"
CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
STUDENT_NAMES = [
    "陈一诺", "林知远", "周雨桐", "吴思齐", "许嘉禾", "郑明哲",
    "苏念安", "何清和", "唐予星", "韩书宁", "沈亦舟", "顾南乔",
]


def _reset(conn) -> None:
    """清空演示库；--reset 属于破坏性操作，README 中已明确说明。"""
    with conn:
        for table in ("sessions", "study_events", "class_members", "audit_log",
                      "classes", "users", "tenants"):
            conn.execute(f"DELETE FROM {table}")
        try:
            conn.execute("DELETE FROM sqlite_sequence")
        except Exception:  # 某些表未使用 AUTOINCREMENT 时 sqlite_sequence 不存在
            pass


def _join_code(conn) -> str:
    if not conn.execute("SELECT 1 FROM classes WHERE join_code = ?",
                        (PREFERRED_JOIN_CODE,)).fetchone():
        return PREFERRED_JOIN_CODE
    while True:
        code = "".join(secrets.choice(CODE_ALPHABET) for _ in range(6))
        if not conn.execute("SELECT 1 FROM classes WHERE join_code = ?", (code,)).fetchone():
            return code


def _seed(conn) -> int:
    """写入完整演示数据，返回 tenant_id。"""
    with conn:
        tenant_id = conn.execute(
            "INSERT INTO tenants (name) VALUES (?)", (TENANT_NAME,)
        ).lastrowid

        teacher_password_hash = hash_password(TEACHER_PASSWORD)
        teachers = [("teacher1@poxiao.demo", "王老师"),
                    ("teacher2@poxiao.demo", "李老师")]
        teacher_ids = []
        for email, name in teachers:
            teacher_ids.append(conn.execute(
                """INSERT INTO users (tenant_id, role, display_name, email, password_hash)
                   VALUES (?, 'teacher', ?, ?, ?)""",
                (tenant_id, name, email, teacher_password_hash),
            ).lastrowid)

        join_code = _join_code(conn)
        class_id = conn.execute(
            """INSERT INTO classes (tenant_id, teacher_id, name, join_code)
               VALUES (?, ?, ?, ?)""",
            (tenant_id, teacher_ids[0], CLASS_NAME, join_code),
        ).lastrowid

        student_password_hash = hash_password(STUDENT_PASSWORD)
        student_ids = []
        for index, name in enumerate(STUDENT_NAMES, start=1):
            email = f"student{index:02d}@poxiao.demo"
            student_id = conn.execute(
                """INSERT INTO users (tenant_id, role, display_name, email, password_hash)
                   VALUES (?, 'student', ?, ?, ?)""",
                (tenant_id, name, email, student_password_hash),
            ).lastrowid
            student_ids.append(student_id)
            conn.execute(
                "INSERT INTO class_members (class_id, student_id) VALUES (?, ?)",
                (class_id, student_id),
            )

        rng = random.Random(20261121)
        today = date.today()
        for offset in range(29, -1, -1):
            day = today - timedelta(days=offset)
            weekday = day.weekday() < 5
            for student_id in student_ids:
                if rng.random() > (0.86 if weekday else 0.58):
                    continue  # 演示“并非人人每天都学”
                minutes = max(8, min(150, round(rng.gauss(62 if weekday else 38, 16))))
                cards = rng.randint(20, 120)
                correct = min(cards, int(cards * rng.uniform(0.64, 0.94)))
                conn.execute(
                    """INSERT INTO study_events
                           (tenant_id, class_id, student_id, event_date, minutes,
                            cards_reviewed, correct_count)
                       VALUES (?, ?, ?, ?, ?, ?, ?)
                       ON CONFLICT (class_id, student_id, event_date) DO UPDATE SET
                           minutes = excluded.minutes,
                           cards_reviewed = excluded.cards_reviewed,
                           correct_count = excluded.correct_count""",
                    (tenant_id, class_id, student_id, day.isoformat(),
                     minutes, cards, correct),
                )

        conn.execute(
            """INSERT INTO audit_log (tenant_id, actor_id, action, detail)
               VALUES (?, ?, 'demo.seed', ?)""",
            (tenant_id, teacher_ids[0], f"tenant={TENANT_NAME}"),
        )
    return tenant_id


def _summary(conn, tenant_id: int) -> None:
    teachers = conn.execute(
        "SELECT display_name, email FROM users WHERE tenant_id = ? AND role = 'teacher' ORDER BY id",
        (tenant_id,),
    ).fetchall()
    students = conn.execute(
        "SELECT display_name, email FROM users WHERE tenant_id = ? AND role = 'student' ORDER BY id",
        (tenant_id,),
    ).fetchall()
    cls = conn.execute(
        "SELECT name, join_code FROM classes WHERE tenant_id = ? ORDER BY id LIMIT 1",
        (tenant_id,),
    ).fetchone()

    print("\n" + "=" * 62)
    print("南工破晓 · 演示数据就绪")
    print("=" * 62)
    if cls:
        print(f"班级：{cls['name']}")
        print(f"加入码：{cls['join_code']}（6 位，大写）")
    print(f"\n教师账号（初始密码 {TEACHER_PASSWORD}）：")
    for row in teachers:
        print(f"  {row['email']:<24} {row['display_name']}")
    print(f"\n学生账号（初始密码 {STUDENT_PASSWORD}）：")
    for row in students:
        print(f"  {row['email']:<24} {row['display_name']}")
    print("\n仪表盘：http://localhost:8000/")
    print("提示：teacher2 没有班级，可用于验证教师隔离；--reset 会清空全部演示数据。\n")


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")

    parser = argparse.ArgumentParser(description="生成南工破晓教师端演示数据")
    parser.add_argument("--reset", action="store_true", help="清空数据库后重建")
    parser.add_argument("--db", default=None, help="覆盖 SQLite 路径（默认 backend/data/poxiao.db）")
    args = parser.parse_args()

    db_path = Path(args.db) if args.db else Path(
        os.getenv("POXIAO_DB", str(DEFAULT_DB_PATH)))
    init_db(db_path)
    conn = connect(db_path)
    try:
        if args.reset:
            _reset(conn)
        existing = conn.execute(
            "SELECT id FROM tenants WHERE name = ?", (TENANT_NAME,)
        ).fetchone()
        if existing:
            print(f"演示数据已存在（数据库：{db_path}）。如需重建请加 --reset。")
            tenant_id = existing["id"]
        else:
            tenant_id = _seed(conn)
            print(f"演示数据已写入：{db_path}")
        _summary(conn, tenant_id)
    finally:
        conn.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
