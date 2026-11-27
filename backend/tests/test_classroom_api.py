"""D4 班级共学 / 匿名问答 / 教师运营 / 隐私合规测试。"""
from __future__ import annotations

import re
import sqlite3
from datetime import date, timedelta

import pytest
from fastapi.testclient import TestClient

from app.db import connect, init_db, schema_version
from app.main import create_app
from app.migrations import LATEST_SCHEMA_VERSION, _V1_STATEMENTS, current_version, migrate

PASSWORD = "Poxiao#2026"
ALIAS_RE = re.compile(r"^同学#[0-9A-F]{4}$")


@pytest.fixture()
def env(tmp_path):
    db_path = tmp_path / "test.db"
    with TestClient(create_app(db_path)) as client:
        yield client, db_path


def register(client: TestClient, role: str, email: str, display_name: str,
             tenant_name: str | None = None) -> dict:
    payload = {
        "email": email, "password": PASSWORD, "display_name": display_name, "role": role,
    }
    if tenant_name is not None:
        payload["tenant_name"] = tenant_name
    response = client.post("/api/auth/register", json=payload)
    assert response.status_code == 201, response.text
    return response.json()


def auth(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def new_teacher(client: TestClient, email: str = "teacher@example.com",
                tenant: str = "学校A", name: str = "测试老师") -> tuple[dict, dict]:
    data = register(client, "teacher", email, name, tenant)
    return data["user"], auth(data["token"])


def create_class(client: TestClient, headers: dict, name: str = "算法班") -> dict:
    response = client.post("/api/classes", json={"name": name}, headers=headers)
    assert response.status_code == 201, response.text
    return response.json()


def add_student(client: TestClient, join_code: str, email: str,
                display_name: str) -> tuple[dict, dict]:
    data = register(client, "student", email, display_name)
    headers = auth(data["token"])
    joined = client.post("/api/classes/join", json={"join_code": join_code}, headers=headers)
    assert joined.status_code == 200, joined.text
    return data["user"], headers


def post_event(client: TestClient, headers: dict, class_id: int, event_date: date,
               minutes: int = 30, cards: int = 40, correct: int = 30) -> dict:
    response = client.post("/api/events/batch", headers=headers, json={"events": [{
        "class_id": class_id, "event_date": event_date.isoformat(), "minutes": minutes,
        "cards_reviewed": cards, "correct_count": correct,
    }]})
    assert response.status_code == 200, response.text
    return response.json()


def make_class_with_students(env, count: int, name: str = "算法班"):
    client, _ = env
    teacher, teacher_headers = new_teacher(client)
    cls = create_class(client, teacher_headers, name)
    students = []
    for index in range(count):
        students.append(add_student(
            client, cls["join_code"], f"s{index}@example.com", f"学生{index}"))
    return teacher, teacher_headers, cls, students


def test_join_and_leave_are_idempotent_and_rebind_tenant(env) -> None:
    client, _ = env
    _, headers_a = new_teacher(client, "a@example.com", "学校A", "甲老师")
    _, headers_b = new_teacher(client, "b@example.com", "学校B", "乙老师")
    class_a = create_class(client, headers_a, "A 班")
    class_b = create_class(client, headers_b, "B 班")
    assert re.fullmatch(r"[A-Z0-9]{6}", class_a["join_code"])

    student = register(client, "student", "s1@example.com", "学生甲")
    headers = auth(student["token"])

    first = client.post("/api/classes/join", json={"join_code": class_a["join_code"].lower()},
                        headers=headers)
    assert first.status_code == 200, first.text
    assert first.json()["already_member"] is False
    assert first.json()["tenant_bound"] is True
    second = client.post("/api/classes/join", json={"join_code": class_a["join_code"]},
                         headers=headers)
    assert second.status_code == 200
    assert second.json()["already_member"] is True
    assert second.json()["member_count"] == 1

    roster = client.get(f"/api/classes/{class_a['id']}/roster", headers=headers_a)
    assert len(roster.json()) == 1

    cross = client.post("/api/classes/join", json={"join_code": class_b["join_code"]},
                        headers=headers)
    assert cross.status_code == 404

    left = client.post(f"/api/classes/{class_a['id']}/leave", headers=headers)
    assert left.status_code == 200, left.text
    assert left.json()["left"] is True
    assert left.json()["already_left"] is False
    assert left.json()["remaining_classes"] == 0
    again = client.post(f"/api/classes/{class_a['id']}/leave", headers=headers)
    assert again.status_code == 200
    assert again.json()["already_left"] is True

    rebind = client.post("/api/classes/join", json={"join_code": class_b["join_code"]},
                         headers=headers)
    assert rebind.status_code == 200, rebind.text
    assert rebind.json()["tenant_bound"] is True
    assert [item["id"] for item in client.get("/api/classes", headers=headers).json()] == [
        class_b["id"]
    ]

    assert client.post("/api/classes/join", json={"join_code": "ZZZZZZ"},
                       headers=headers).status_code == 404
    assert client.post("/api/classes/join", json={"join_code": class_b["join_code"]},
                       headers=headers_a).status_code == 403
    assert client.post("/api/classes/join", json={"join_code": class_b["join_code"]}
                       ).status_code == 401
    assert client.post(f"/api/classes/{class_b['id']}/leave",
                       headers=headers_a).status_code == 403


def test_costudy_goal_aggregates_optout_and_no_individual_rows(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 5)
    today = date.today()
    goal = client.post(
        f"/api/classes/{cls['id']}/goals",
        json={"title": "本周共学 100 分钟", "goal_type": "minutes", "target_value": 100,
              "period_start": today.isoformat()},
        headers=teacher_headers,
    )
    assert goal.status_code == 201, goal.text
    goal_id = goal.json()["id"]
    assert goal.json()["participants"] == 5

    post_event(client, students[0][1], cls["id"], today, minutes=20)
    post_event(client, students[1][1], cls["id"], today, minutes=30)
    post_event(client, students[2][1], cls["id"], today, minutes=10)

    overview = client.get(f"/api/classes/{cls['id']}/co-study", headers=students[0][1])
    assert overview.status_code == 200, overview.text
    body = overview.json()
    item = body["goals"][0]
    assert item["total_progress"] == 60
    assert item["percent"] == 60.0
    assert item["remaining"] == 40
    assert item["participants"] == 5
    assert item["opted_out_by_me"] is False
    for forbidden in ("学生0", "学生1", "s0@example.com", "student_id", "display_name"):
        assert forbidden not in overview.text

    opt_out = client.post(f"/api/classes/{cls['id']}/goals/{goal_id}/opt-out",
                          headers=students[0][1])
    assert opt_out.status_code == 200
    assert opt_out.json() == {"goal_id": goal_id, "opted_out": True, "already": False}
    repeat = client.post(f"/api/classes/{cls['id']}/goals/{goal_id}/opt-out",
                         headers=students[0][1])
    assert repeat.json()["already"] is True

    after = client.get(f"/api/classes/{cls['id']}/co-study", headers=students[0][1]).json()
    assert after["goals"][0]["total_progress"] == 40  # 20 分钟被排除
    assert after["goals"][0]["participants"] == 4
    assert after["goals"][0]["opted_out_count"] == 1
    assert after["goals"][0]["opted_out_by_me"] is True

    opt_in = client.post(f"/api/classes/{cls['id']}/goals/{goal_id}/opt-in",
                         headers=students[0][1])
    assert opt_in.json()["opted_out"] is False
    restored = client.get(f"/api/classes/{cls['id']}/co-study", headers=students[0][1]).json()
    assert restored["goals"][0]["total_progress"] == 60

    teacher_view = client.get(f"/api/classes/{cls['id']}/co-study", headers=teacher_headers)
    assert teacher_view.status_code == 200
    assert teacher_view.json()["goals"][0]["opted_out_by_me"] is False

    duplicate = client.post(
        f"/api/classes/{cls['id']}/goals",
        json={"title": "重复", "goal_type": "minutes", "target_value": 10,
              "period_start": today.isoformat()},
        headers=teacher_headers,
    )
    assert duplicate.status_code == 409

    task_goal = client.post(
        f"/api/classes/{cls['id']}/goals",
        json={"title": "本周完成任务", "goal_type": "tasks", "target_value": 10,
              "period_start": (today + timedelta(days=7)).isoformat()},
        headers=teacher_headers,
    )
    assert task_goal.status_code == 201
    assert task_goal.json()["goal_type"] == "tasks"

    assert client.post(f"/api/classes/{cls['id']}/goals",
                       json={"title": "x", "goal_type": "minutes", "target_value": 0},
                       headers=teacher_headers).status_code == 422
    assert client.post(f"/api/classes/{cls['id']}/goals",
                       json={"title": "x", "goal_type": "minutes", "target_value": 10},
                       headers=students[0][1]).status_code == 403

    outsider = register(client, "student", "outsider@example.com", "外部学生")
    assert client.get(f"/api/classes/{cls['id']}/co-study",
                      headers=auth(outsider["token"])).status_code == 404


def test_task_goal_counts_completed_study_days(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 2)
    today = date.today()
    goal = client.post(
        f"/api/classes/{cls['id']}/goals",
        json={"title": "完成 10 次学习", "goal_type": "tasks", "target_value": 10,
              "period_start": (today - timedelta(days=1)).isoformat()},
        headers=teacher_headers,
    ).json()

    for student in students:
        post_event(client, student[1], cls["id"], today, minutes=10)
        post_event(client, student[1], cls["id"], today - timedelta(days=1), minutes=10)

    view = client.get(f"/api/classes/{cls['id']}/co-study", headers=teacher_headers).json()
    item = view["goals"][0]
    assert item["id"] == goal["id"]
    assert item["total_progress"] == 4
    assert item["target_value"] == 10
    assert item["percent"] == 40.0


def test_anonymous_qa_flow_moderation_and_no_identity(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 6)
    asker, asker_headers = students[0]
    answerer_headers = students[1][1]

    question = client.post(f"/api/classes/{cls['id']}/qa/questions",
                           json={"body": "这道题怎么理解？"}, headers=asker_headers)
    assert question.status_code == 201, question.text
    question_id = question.json()["id"]
    assert ALIAS_RE.fullmatch(question.json()["alias"])
    for forbidden in (asker["display_name"], "s0@example.com", "display_name", "student_id"):
        assert forbidden not in question.text

    answer = client.post(f"/api/classes/{cls['id']}/qa/questions/{question_id}/answers",
                         json={"body": "可以先画图，再看边界。"}, headers=answerer_headers)
    assert answer.status_code == 201
    assert ALIAS_RE.fullmatch(answer.json()["alias"])

    listing = client.get(f"/api/classes/{cls['id']}/qa/questions", headers=asker_headers)
    assert listing.status_code == 200
    assert listing.json()["questions"][0]["body"] == "这道题怎么理解？"
    assert listing.json()["questions"][0]["answers"][0]["body"] == "可以先画图，再看边界。"
    for forbidden in ("学生0", "学生1", "s0@example.com", "s1@example.com"):
        assert forbidden not in listing.text

    report = client.post(f"/api/classes/{cls['id']}/qa/questions/{question_id}/report",
                         json={"reason": "spam"}, headers=students[2][1])
    assert report.status_code == 200
    assert report.json()["status"] == "open"
    repeat = client.post(f"/api/classes/{cls['id']}/qa/questions/{question_id}/report",
                         json={"reason": "spam"}, headers=students[2][1])
    assert repeat.json()["already_reported"] is True

    assert client.get(f"/api/classes/{cls['id']}/qa/questions",
                      headers=teacher_headers).status_code == 403

    moderation = client.get(f"/api/classes/{cls['id']}/qa/moderation", headers=teacher_headers)
    assert moderation.status_code == 200
    payload = moderation.json()
    assert payload["counts"]["open_reports"] == 1
    assert payload["reports"][0]["target_id"] == question_id
    for forbidden in ("这道题怎么理解", "同学#", "学生0", "@example.com"):
        assert forbidden not in moderation.text

    hidden = client.post(f"/api/classes/{cls['id']}/qa/moderation",
                         json={"target_type": "question", "target_id": question_id,
                               "action": "hide"}, headers=teacher_headers)
    assert hidden.status_code == 200
    assert hidden.json()["status"] == "hidden"
    assert client.get(f"/api/classes/{cls['id']}/qa/questions",
                      headers=asker_headers).json()["questions"] == []
    hidden_counts = client.get(f"/api/classes/{cls['id']}/qa/moderation",
                               headers=teacher_headers).json()["counts"]
    assert hidden_counts["questions_hidden"] == 1
    assert hidden_counts["open_reports"] == 0

    restored = client.post(f"/api/classes/{cls['id']}/qa/moderation",
                           json={"target_type": "question", "target_id": question_id,
                                 "action": "restore"}, headers=teacher_headers)
    assert restored.json()["status"] == "visible"
    assert len(client.get(f"/api/classes/{cls['id']}/qa/questions",
                          headers=asker_headers).json()["questions"]) == 1

    deleted = client.post(f"/api/classes/{cls['id']}/qa/moderation",
                          json={"target_type": "question", "target_id": question_id,
                                "action": "delete"}, headers=teacher_headers)
    assert deleted.json()["status"] == "deleted"
    assert client.get(f"/api/classes/{cls['id']}/qa/questions",
                      headers=asker_headers).json()["questions"] == []
    assert client.post(f"/api/classes/{cls['id']}/qa/questions/{question_id}/report",
                       json={"reason": "spam"}, headers=students[2][1]).status_code == 404

    own = client.post(f"/api/classes/{cls['id']}/qa/questions",
                      json={"body": "第二个问题"}, headers=answerer_headers).json()
    assert client.post(f"/api/classes/{cls['id']}/qa/questions/{own['id']}/delete",
                       headers=asker_headers).status_code == 403
    assert client.post(f"/api/classes/{cls['id']}/qa/questions/{own['id']}/delete",
                       headers=answerer_headers).status_code == 200
    assert all(item["id"] != own["id"] for item in client.get(
        f"/api/classes/{cls['id']}/qa/questions", headers=asker_headers).json()["questions"])

    outsider = register(client, "student", "outsider@example.com", "外部学生")
    outsider_headers = auth(outsider["token"])
    assert client.get(f"/api/classes/{cls['id']}/qa/questions",
                      headers=outsider_headers).status_code == 404
    assert client.post(f"/api/classes/{cls['id']}/qa/questions", json={"body": "x"},
                       headers=outsider_headers).status_code == 404
    assert client.post(f"/api/classes/{cls['id']}/qa/questions", json={"body": "x"},
                       headers=teacher_headers).status_code == 403
    assert client.post(f"/api/classes/{cls['id']}/qa/questions", json={"body": "   "},
                       headers=asker_headers).status_code == 422
    assert client.post(f"/api/classes/{cls['id']}/qa/questions", json={"body": "x" * 501},
                       headers=asker_headers).status_code == 422


def test_teacher_posts_trends_referrals_and_teacher_only_access(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 5)
    today = date.today()

    assignment = client.post(f"/api/classes/{cls['id']}/posts", json={
        "kind": "assignment", "title": "阅读第一章", "body": "完成课后练习",
        "due_date": (today + timedelta(days=2)).isoformat(),
    }, headers=teacher_headers)
    assert assignment.status_code == 201, assignment.text
    announcement = client.post(f"/api/classes/{cls['id']}/posts", json={
        "kind": "announcement", "title": "周五班会", "body": "带好笔记本",
    }, headers=teacher_headers)
    assert announcement.status_code == 201

    posts = client.get(f"/api/classes/{cls['id']}/posts", headers=students[0][1])
    assert posts.status_code == 200
    assert [item["kind"] for item in posts.json()] == ["announcement", "assignment"]
    assert "@" not in posts.text
    assert client.post(f"/api/classes/{cls['id']}/posts", json={"kind": "assignment",
                                                                 "title": "x"},
                       headers=students[0][1]).status_code == 403
    assert client.post(f"/api/classes/{cls['id']}/posts/{assignment.json()['id']}/delete",
                       headers=students[0][1]).status_code == 403
    assert client.post(f"/api/classes/{cls['id']}/posts/{assignment.json()['id']}/delete",
                       headers=teacher_headers).status_code == 200

    for index, student in enumerate(students):
        post_event(client, student[1], cls["id"], today, minutes=20 + index,
                   cards=20, correct=16)

    trends = client.get(f"/api/classes/{cls['id']}/trends", params={"weeks": 4},
                        headers=teacher_headers)
    assert trends.status_code == 200, trends.text
    assert trends.json()["aggregate_only"] is True
    assert len(trends.json()["weeks"]) == 4
    for forbidden in ("学生0", "s0@example.com", "student_id", "display_name"):
        assert forbidden not in trends.text

    referrals = client.get(f"/api/classes/{cls['id']}/referrals", headers=teacher_headers)
    assert referrals.status_code == 200, referrals.text
    body = referrals.json()
    assert body["aggregate_only"] is True
    assert body["basis"]["total_students"] == 5
    assert len(body["suggestions"]) >= 1
    for forbidden in ("学生0", "s0@example.com", "student_id", "display_name"):
        assert forbidden not in referrals.text

    empty_teacher, empty_headers = new_teacher(
        client, "empty@example.com", "学校B", "乙老师")
    empty_class = create_class(client, empty_headers, "空班")
    empty_ref = client.get(f"/api/classes/{empty_class['id']}/referrals",
                           headers=empty_headers).json()
    assert any(item["id"] == "no_activity" for item in empty_ref["suggestions"])

    assert client.get(f"/api/classes/{cls['id']}/trends",
                      headers=students[0][1]).status_code == 403
    assert client.get(f"/api/classes/{cls['id']}/referrals",
                      headers=students[0][1]).status_code == 403
    assert client.get(f"/api/classes/{cls['id']}/trends",
                      headers=empty_headers).status_code == 404
    assert client.get(f"/api/classes/{cls['id']}/posts",
                      headers=empty_headers).status_code == 404


def test_weekly_report_export_json_csv_and_k_anonymity(env) -> None:
    client, _ = env
    _, teacher_headers, small_class, small_students = make_class_with_students(
        env, 4, "小班")
    today = date.today()
    for student in small_students:
        post_event(client, student[1], small_class["id"], today, minutes=15)

    csv_response = client.get(
        f"/api/classes/{small_class['id']}/weekly-report/export",
        params={"week_start": today.isoformat(), "format": "csv"},
        headers=teacher_headers,
    )
    assert csv_response.status_code == 200, csv_response.text
    assert csv_response.text.startswith("\ufeff")
    assert "个人明细已抑制,是" in csv_response.text
    assert "学生0" not in csv_response.text
    assert "s0@example.com" not in csv_response.text
    assert "k>=5" in csv_response.text
    assert "attachment" in csv_response.headers["content-disposition"]

    json_response = client.get(
        f"/api/classes/{small_class['id']}/weekly-report/export",
        params={"week_start": today.isoformat(), "format": "json"},
        headers=teacher_headers,
    )
    assert json_response.status_code == 200
    exported = json_response.json()
    assert exported["report"]["suppressed"] is True
    assert exported["report"]["students"] == []
    assert exported["privacy"]["individual_rows_included"] is False
    assert exported["privacy"]["emails_included"] is False
    assert "@" not in json_response.text

    # 5 人班级达到 k 阈值，CSV 可以包含显示名，但仍不含邮箱。
    _, headers_five = new_teacher(client, "five@example.com", "学校C", "丙老师")
    class_five = create_class(client, headers_five, "五人班")
    for index in range(5):
        _, student_headers = add_student(
            client, class_five["join_code"], f"five{index}@example.com", f"成员{index}")
        post_event(client, student_headers, class_five["id"], today, minutes=10)
    five_csv = client.get(
        f"/api/classes/{class_five['id']}/weekly-report/export",
        params={"week_start": today.isoformat(), "format": "csv"},
        headers=headers_five,
    )
    assert five_csv.status_code == 200
    assert "成员0" in five_csv.text
    assert "five0@example.com" not in five_csv.text
    assert "个人明细已抑制,否" in five_csv.text

    assert client.get(
        f"/api/classes/{class_five['id']}/weekly-report/export",
        params={"week_start": today.isoformat(), "format": "xml"},
        headers=headers_five,
    ).status_code == 422
    assert client.get(
        f"/api/classes/{class_five['id']}/weekly-report/export",
        params={"week_start": today.isoformat()},
        headers=small_students[0][1],
    ).status_code == 403


def test_class_export_and_teacher_surfaces_hide_question_text_and_email(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 5)
    today = date.today()
    sentinel = "这是绝不应出现在教师报表里的提问正文"
    question = client.post(f"/api/classes/{cls['id']}/qa/questions",
                           json={"body": sentinel}, headers=students[0][1]).json()
    client.post(f"/api/classes/{cls['id']}/qa/questions/{question['id']}/report",
                json={"reason": "other"}, headers=students[1][1])
    for student in students:
        post_event(client, student[1], cls["id"], today, minutes=12)
    client.post(f"/api/classes/{cls['id']}/posts", json={
        "kind": "announcement", "title": "周会", "body": "带笔记本",
    }, headers=teacher_headers)

    responses = [
        client.get(f"/api/classes/{cls['id']}/roster", headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/weekly-report",
                   params={"week_start": today.isoformat()}, headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/weekly-report/export",
                   params={"week_start": today.isoformat(), "format": "json"},
                   headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/weekly-report/export",
                   params={"week_start": today.isoformat(), "format": "csv"},
                   headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/trends", headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/referrals", headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/qa/moderation", headers=teacher_headers),
        client.get(f"/api/classes/{cls['id']}/export", headers=teacher_headers),
        client.get("/api/audit", headers=teacher_headers),
    ]
    for response in responses:
        assert response.status_code == 200, response.text
        assert sentinel not in response.text
        assert "@" not in response.text

    class_export = client.get(f"/api/classes/{cls['id']}/export", headers=teacher_headers)
    payload = class_export.json()
    assert payload["privacy"]["student_rows_included"] is False
    assert payload["privacy"]["qa_text_included"] is False
    assert payload["privacy"]["emails_included"] is False
    assert payload["aggregates"]["qa_counts"]["questions_visible"] == 1

    assert client.get(f"/api/classes/{cls['id']}/qa/questions",
                      headers=teacher_headers).status_code == 403


def test_privacy_policy_retention_audit_and_access_control(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 2)
    student_headers = students[0][1]

    policy = client.get("/api/privacy/policy", headers=student_headers)
    assert policy.status_code == 200
    assert policy.json()["retention_days"] == 365
    assert policy.json()["k_anonymity"] == 5
    assert "@" not in policy.text

    updated = client.post("/api/privacy/retention", json={"retention_days": 180},
                          headers=teacher_headers)
    assert updated.status_code == 200
    assert updated.json()["retention_days"] == 180
    assert client.get("/api/privacy/policy",
                      headers=student_headers).json()["retention_days"] == 180
    assert client.post("/api/privacy/retention", json={"retention_days": 180},
                       headers=student_headers).status_code == 403
    assert client.post("/api/privacy/retention", json={"retention_days": 6},
                       headers=teacher_headers).status_code == 422
    assert client.post("/api/privacy/retention", json={"retention_days": 5000},
                       headers=teacher_headers).status_code == 422

    client.post(f"/api/classes/{cls['id']}/goals", json={
        "title": "审计目标", "goal_type": "minutes", "target_value": 100,
    }, headers=teacher_headers)
    audit = client.get("/api/audit", params={"limit": 50}, headers=teacher_headers)
    assert audit.status_code == 200
    actions = [entry["action"] for entry in audit.json()["entries"]]
    assert "privacy.retention" in actions
    assert "co_study.goal.create" in actions
    assert "@" not in audit.text
    filtered = client.get("/api/audit", params={"action_prefix": "privacy."},
                          headers=teacher_headers)
    assert all(entry["action"].startswith("privacy.") for entry in filtered.json()["entries"])
    assert client.get("/api/audit", headers=student_headers).status_code == 403
    assert client.get("/api/audit").status_code == 401


def test_self_export_and_delete_account(env) -> None:
    client, _ = env
    _, teacher_headers, cls, students = make_class_with_students(env, 2)
    student, student_headers = students[0]
    other_headers = students[1][1]
    today = date.today()
    post_event(client, student_headers, cls["id"], today, minutes=33)
    own_question = client.post(f"/api/classes/{cls['id']}/qa/questions",
                               json={"body": "我自己的问题"}, headers=student_headers).json()
    client.post(f"/api/classes/{cls['id']}/qa/questions",
                json={"body": "另一个人的问题"}, headers=other_headers)

    export = client.get("/api/privacy/export", headers=student_headers)
    assert export.status_code == 200, export.text
    body = export.json()
    assert body["account"]["id"] == student["id"]
    assert body["account"]["role"] == "student"
    assert body["study_events"][0]["minutes"] == 33
    assert body["anonymous_qa"]["questions"][0]["body"] == "我自己的问题"
    for forbidden in ("另一个人的问题", "@example.com"):
        assert forbidden not in export.text

    bad_confirm = client.post("/api/privacy/delete-account",
                              json={"password": PASSWORD, "confirm": "NO"},
                              headers=student_headers)
    assert bad_confirm.status_code == 400
    bad_password = client.post("/api/privacy/delete-account",
                               json={"password": "wrong-password", "confirm": "DELETE"},
                               headers=student_headers)
    assert bad_password.status_code == 401

    deleted = client.post("/api/privacy/delete-account",
                          json={"password": PASSWORD, "confirm": "delete"},
                          headers=student_headers)
    assert deleted.status_code == 200, deleted.text
    assert deleted.json()["deleted"] is True
    assert deleted.json()["counts"]["study_events"] == 1
    assert deleted.json()["counts"]["qa_questions"] == 1
    assert client.get("/api/me", headers=student_headers).status_code == 401
    roster = client.get(f"/api/classes/{cls['id']}/roster", headers=teacher_headers).json()
    assert [row["student_id"] for row in roster] == [students[1][0]["id"]]
    assert "@" not in deleted.text

    audit = client.get("/api/audit", params={"action_prefix": "privacy.delete_account"},
                       headers=teacher_headers)
    assert audit.status_code == 200
    assert audit.json()["entries"]


def test_delete_class_requires_confirmation_and_is_audited(env) -> None:
    client, db_path = env
    _, teacher_headers, cls, students = make_class_with_students(env, 2)
    today = date.today()
    post_event(client, students[0][1], cls["id"], today, minutes=10)
    client.post(f"/api/classes/{cls['id']}/posts", json={
        "kind": "announcement", "title": "通知", "body": "内容",
    }, headers=teacher_headers)
    client.post(f"/api/classes/{cls['id']}/qa/questions", json={"body": "提问"},
                headers=students[0][1])

    assert client.post(f"/api/classes/{cls['id']}/delete", json={"confirm": "NO"},
                       headers=teacher_headers).status_code == 400
    assert client.post(f"/api/classes/{cls['id']}/delete", json={"confirm": "DELETE"},
                       headers=students[0][1]).status_code == 403
    _, other_headers = new_teacher(client, "other@example.com", "学校B", "其他老师")
    assert client.post(f"/api/classes/{cls['id']}/delete", json={"confirm": "DELETE"},
                       headers=other_headers).status_code == 404

    deleted = client.post(f"/api/classes/{cls['id']}/delete", json={"confirm": "DELETE"},
                          headers=teacher_headers)
    assert deleted.status_code == 200, deleted.text
    assert deleted.json()["counts"]["class_members"] == 2
    assert deleted.json()["counts"]["study_events"] == 1
    assert deleted.json()["counts"]["qa_questions"] == 1
    assert client.get("/api/classes", headers=teacher_headers).json() == []
    assert client.get(f"/api/classes/{cls['id']}/weekly-report/export",
                      params={"week_start": today.isoformat(), "format": "json"},
                      headers=teacher_headers).status_code == 404

    audit = client.get("/api/audit", params={"action_prefix": "privacy.delete_class"},
                       headers=teacher_headers)
    assert any(entry["action"] == "privacy.delete_class"
               for entry in audit.json()["entries"])
    assert "@" not in audit.text

    # 直接确认级联删除确实落库，而不是只隐藏。
    conn = connect(db_path)
    try:
        assert conn.execute("SELECT COUNT(*) FROM classes WHERE id = ?",
                            (cls["id"],)).fetchone()[0] == 0
        assert conn.execute("SELECT COUNT(*) FROM study_events WHERE class_id = ?",
                            (cls["id"],)).fetchone()[0] == 0
    finally:
        conn.close()


def test_teacher_account_deletion_cascades_classes(env) -> None:
    client, db_path = env
    teacher, teacher_headers = new_teacher(client, "owner@example.com", "学校A", "班主任")
    cls = create_class(client, teacher_headers, "将被级联删除")
    add_student(client, cls["join_code"], "s@example.com", "学生")

    deleted = client.post("/api/privacy/delete-account",
                          json={"password": PASSWORD, "confirm": "DELETE"},
                          headers=teacher_headers)
    assert deleted.status_code == 200, deleted.text
    assert deleted.json()["counts"]["classes"] == 1
    assert client.get("/api/me", headers=teacher_headers).status_code == 401

    conn = connect(db_path)
    try:
        assert conn.execute("SELECT COUNT(*) FROM classes WHERE id = ?",
                            (cls["id"],)).fetchone()[0] == 0
        assert conn.execute("SELECT COUNT(*) FROM users WHERE id = ?",
                            (teacher["id"],)).fetchone()[0] == 0
    finally:
        conn.close()


def test_migration_runner_preserves_legacy_rows_and_is_idempotent(tmp_path) -> None:
    db_path = tmp_path / "legacy.db"
    conn = connect(db_path)
    try:
        for statement in _V1_STATEMENTS:
            conn.execute(statement)
        conn.execute("INSERT INTO tenants (id, name) VALUES (1, '旧学校')")
        conn.execute(
            """
            INSERT INTO users (id, tenant_id, role, display_name, email, password_hash)
            VALUES (1, 1, 'teacher', '旧老师', 'legacy@example.com', 'x')
            """
        )
        conn.execute(
            """
            INSERT INTO classes (id, tenant_id, teacher_id, name, join_code)
            VALUES (1, 1, 1, '旧班级', 'OLD001')
            """
        )
        conn.execute(
            "INSERT INTO class_members (class_id, student_id) VALUES (1, 1)"
        )
        conn.execute(
            """
            INSERT INTO study_events
                (id, tenant_id, class_id, student_id, event_date, minutes,
                 cards_reviewed, correct_count)
            VALUES (1, 1, 1, 1, '2026-11-20', 42, 10, 8)
            """
        )
        conn.execute(
            "INSERT INTO audit_log (tenant_id, actor_id, action) VALUES (1, 1, 'legacy.seed')"
        )
        conn.commit()
        assert current_version(conn) == 0
        with pytest.raises(ValueError):
            # 目标版本高于程序已知版本时必须拒绝，而不是继续执行未知迁移。
            migrate(conn, target=LATEST_SCHEMA_VERSION + 1)
    finally:
        conn.close()

    init_db(db_path)
    init_db(db_path)  # 幂等：第二次不应重复建表或丢数据

    assert schema_version(db_path) == LATEST_SCHEMA_VERSION == 3
    conn = connect(db_path)
    try:
        assert current_version(conn) == 3
        assert conn.execute("SELECT name FROM tenants WHERE id = 1").fetchone()["name"] == "旧学校"
        assert conn.execute("SELECT COUNT(*) FROM users").fetchone()[0] == 1
        assert conn.execute("SELECT COUNT(*) FROM classes").fetchone()[0] == 1
        assert conn.execute("SELECT COUNT(*) FROM study_events").fetchone()[0] == 1
        assert conn.execute("SELECT COUNT(*) FROM class_members").fetchone()[0] == 1
        assert conn.execute("SELECT action FROM audit_log").fetchone()["action"] == "legacy.seed"
        assert conn.execute("SELECT retention_days FROM tenants WHERE id = 1"
                            ).fetchone()["retention_days"] == 365
        tables = {row[0] for row in conn.execute(
            "SELECT name FROM sqlite_master WHERE type = 'table'").fetchall()}
        for table in ("class_goals", "class_goal_optouts", "qa_questions", "qa_answers",
                      "qa_reports", "class_posts"):
            assert table in tables
        with pytest.raises(RuntimeError):
            migrate(conn, target=1)
    finally:
        conn.close()


def test_migrations_do_not_drop_demo_data_on_existing_v2_database(tmp_path) -> None:
    db_path = tmp_path / "v2.db"
    with TestClient(create_app(db_path)) as client:
        teacher = register(client, "teacher", "t@example.com", "老师", "学校")
        headers = auth(teacher["token"])
        cls = create_class(client, headers)
        add_student(client, cls["join_code"], "s@example.com", "学生")
        assert schema_version(db_path) == LATEST_SCHEMA_VERSION

    conn = connect(db_path)
    before = {
        table: conn.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0]
        for table in ("tenants", "users", "classes", "class_members")
    }
    conn.close()

    init_db(db_path)

    conn = connect(db_path)
    try:
        after = {
            table: conn.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0]
            for table in ("tenants", "users", "classes", "class_members")
        }
        assert after == before
        assert after["users"] == 2
        assert after["class_members"] == 1
    finally:
        conn.close()
