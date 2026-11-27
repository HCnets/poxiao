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

TENANT_NAME = "计算机与信息工程学院"
TEACHER_PASSWORD = "Teacher#2026"
STUDENT_PASSWORD = "Student#2026"
CLASS_NAME = "2024 级数据结构 1 班"
PREFERRED_JOIN_CODE = "PX2026"
CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
STUDENT_NAMES = [
    "王小明", "李思雨", "张浩然", "陈美琪", "刘子轩", "赵欣怡", "周梓涵", "吴俊杰", "孙雨桐", "郑凯文",
    "林一诺", "何清和", "唐予星", "韩书宁", "沈亦舟", "顾南乔", "许嘉禾", "苏念安", "周雨桐", "林知远",
    "陈一诺", "吴思齐", "郑明哲", "王梓萱", "李昊然", "张雨欣", "刘泽宇", "陈子涵", "杨浩然", "黄诗涵",
    "赵子墨", "周欣妍", "吴雨泽", "徐嘉怡", "孙铭泽", "马思远", "朱雨桐", "胡一鸣", "郭思涵", "何雨轩",
    "高欣怡", "罗子涵",
]


def _reset(conn) -> None:
    """清空演示库；--reset 属于破坏性操作，README 中已明确说明。"""
    with conn:
        for table in ("sessions", "class_task_members", "class_tasks",
                      "class_warning_actions", "student_weak_points",
                      "study_events", "class_members", "audit_log",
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
        teachers = [("teacher1@poxiao.demo", "李老师"),
                    ("teacher2@poxiao.demo", "王老师")]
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

        # 预警分布：前 5 人连续 3 天未学习，接下来 8 人连续 2 天，
        # 其余保持活跃；用于教师端高风险/中风险/低风险三档演示。
        for index, student_id in enumerate(student_ids):
            if index < 5:
                cutoff = (today - timedelta(days=3)).isoformat()
            elif index < 13:
                cutoff = (today - timedelta(days=2)).isoformat()
            else:
                continue
            conn.execute(
                "DELETE FROM study_events WHERE student_id = ? AND event_date > ?",
                (student_id, cutoff),
            )

        # 排行演示：让 student01（王小明）本周 240 分钟、排第 3；
        # 前两名 320/280 分钟。王小明前 4 天学习、后 3 天未学，仍归高风险。
        for index, target_minutes in [(0, 240), (19, 320), (29, 280)]:
            if index >= len(student_ids):
                continue
            student_id = student_ids[index]
            conn.execute(
                "DELETE FROM study_events WHERE student_id = ? AND event_date >= ?",
                (student_id, (today - timedelta(days=6)).isoformat()),
            )
            days_count = 3
            for offset in range(days_count):
                day = today - timedelta(days=2 - offset)
                per_day = target_minutes // days_count
                cards = 40 if index == 0 else per_day + 10
                correct = 10 if index == 0 else int(cards * 0.86)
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
                     per_day, cards, correct),
                )

        # 教师任务：对齐新班级 UI 的“本周完成 50 道真题”
        created_at = (today - timedelta(days=3)).isoformat() + "T09:00:00Z"
        task_id = conn.execute(
            """INSERT INTO class_tasks
                   (tenant_id, class_id, teacher_id, title, description, task_type,
                    target_value, target_unit, deadline, points, status, created_at)
               VALUES (?, ?, ?, ?, ?, 'practice', 50, 'questions', ?, 320, 'active', ?)""",
            (tenant_id, class_id, teacher_ids[0],
             "本周完成 50 道真题", "坚持刷题，积累经验，一起进步！",
             (today + timedelta(days=3)).isoformat(), created_at),
        ).lastrowid
        for student_id in student_ids[:28]:
            conn.execute(
                "INSERT OR IGNORE INTO class_task_members (task_id, student_id, tenant_id) VALUES (?, ?, ?)",
                (task_id, student_id, tenant_id),
            )

        # 预警处理状态：一部分已提醒/已处理，其余走默认待处理/无需处理
        for index, status in [(4, "reminded"), (6, "handled"), (7, "handled"),
                              (8, "none"), (9, "none")]:
            if index < len(student_ids):
                conn.execute(
                    """INSERT OR REPLACE INTO class_warning_actions
                           (class_id, student_id, tenant_id, status, teacher_id, updated_at)
                       VALUES (?, ?, ?, ?, ?, ?)""",
                    (class_id, student_ids[index], tenant_id, status,
                     teacher_ids[0], iso_utc()),
                )

        # 学生薄弱点（教师端/学生详情使用；后续可由真实错题分析覆盖）
        weak_names = ["树的遍历", "图的应用", "哈希表", "动态规划", "时间复杂度"]
        for index, student_id in enumerate(student_ids):
            for point_index, name in enumerate(weak_names):
                mastery = max(35, min(82, 42 + (index * 3 + point_index * 7) % 38))
                conn.execute(
                    """INSERT OR REPLACE INTO student_weak_points
                           (tenant_id, class_id, student_id, name, mastery, updated_at)
                       VALUES (?, ?, ?, ?, ?, ?)""",
                    (tenant_id, class_id, student_id, name, mastery, iso_utc()),
                )

        # 班级公告 / 作业通知
        conn.execute(
            """INSERT INTO class_posts
                   (tenant_id, class_id, teacher_id, kind, title, body, due_date, created_at)
               VALUES (?, ?, ?, 'announcement', ?, ?, NULL, ?)""",
            (tenant_id, class_id, teacher_ids[0],
             "关于期中考试安排的通知", "本周开始进入第二章内容，请大家按时完成共学任务。",
             iso_utc()),
        )
        conn.execute(
            """INSERT INTO class_posts
                   (tenant_id, class_id, teacher_id, kind, title, body, due_date, created_at)
               VALUES (?, ?, ?, 'assignment', ?, ?, ?, ?)""",
            (tenant_id, class_id, teacher_ids[0],
             "第二章 · 线性表习题讨论", "完成课后习题 1-10，周四前提交。",
             (today + timedelta(days=3)).isoformat(), iso_utc()),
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
