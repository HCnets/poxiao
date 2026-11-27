"""D4 教师运营接口测试：任务、排行、预警、概览、学生详情、动态。"""
from __future__ import annotations

from datetime import date, timedelta

import pytest
from fastapi.testclient import TestClient

from app.main import create_app

PASSWORD = "Poxiao#2026"


@pytest.fixture()
def env(tmp_path):
    with TestClient(create_app(tmp_path / "ops.db")) as client:
        yield client


def register(client: TestClient, role: str, email: str, name: str, tenant: str | None = None) -> dict:
    payload = {"email": email, "password": PASSWORD, "display_name": name, "role": role}
    if tenant:
        payload["tenant_name"] = tenant
    response = client.post("/api/auth/register", json=payload)
    assert response.status_code == 201, response.text
    return response.json()


def auth(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def setup_class(client: TestClient, students: int = 6):
    teacher = register(client, "teacher", "t@ops.demo", "李老师", "计算机学院")
    headers = auth(teacher["token"])
    created = client.post("/api/classes", json={"name": "2024 级数据结构 1 班"}, headers=headers)
    assert created.status_code == 201, created.text
    cls = created.json()
    members = []
    for index in range(students):
        student = register(client, "student", f"s{index}@ops.demo", f"学生{index}")
        student_headers = auth(student["token"])
        joined = client.post("/api/classes/join", json={"join_code": cls["join_code"]}, headers=student_headers)
        assert joined.status_code == 200, joined.text
        members.append((student["user"], student_headers))
    return teacher, headers, cls, members


def post_event(client: TestClient, headers: dict, class_id: int, day: date,
               minutes: int = 30, cards: int = 40, correct: int = 30) -> None:
    response = client.post("/api/events/batch", headers=headers, json={"events": [{
        "class_id": class_id, "event_date": day.isoformat(),
        "minutes": minutes, "cards_reviewed": cards, "correct_count": correct,
    }]})
    assert response.status_code == 200, response.text


def test_teacher_dashboard_ranking_and_warnings(env) -> None:
    client = env
    teacher, headers, cls, members = setup_class(client)
    today = date.today()
    for offset, (_, student_headers) in enumerate(members[:-1]):
        post_event(client, student_headers, cls["id"], today, minutes=20 + offset * 5)
    # 让最后一位学生长期不活跃（不写入今天的事件）
    stale_user, stale_headers = members[-1]
    post_event(client, stale_headers, cls["id"], today - timedelta(days=10), minutes=5)

    dashboard = client.get(f"/api/classes/{cls['id']}/dashboard", headers=headers)
    assert dashboard.status_code == 200, dashboard.text
    data = dashboard.json()
    assert data["student_count"] == 6
    assert data["teacher_name"] == "李老师"
    assert data["college"] == "计算机学院"
    assert len(data["trend"]) == 7
    assert data["recent_submissions"]

    ranking = client.get(f"/api/classes/{cls['id']}/ranking?range=week", headers=headers)
    assert ranking.status_code == 200, ranking.text
    assert len(ranking.json()["members"]) == 6
    assert ranking.json()["members"][0]["minutes"] >= ranking.json()["members"][-1]["minutes"]

    warnings = client.get(f"/api/classes/{cls['id']}/warnings", headers=headers)
    assert warnings.status_code == 200, warnings.text
    warning_data = warnings.json()
    assert warning_data["total"] == 6
    assert warning_data["high"] + warning_data["medium"] + warning_data["low"] == 6
    target = next(item for item in warning_data["students"] if item["display_name"] == stale_user["display_name"])
    assert target["risk"] == "high"

    action = client.post(
        f"/api/classes/{cls['id']}/warnings/{target['student_id']}/action",
        headers=headers, json={"status": "reminded"},
    )
    assert action.status_code == 200, action.text
    refreshed = client.get(f"/api/classes/{cls['id']}/warnings", headers=headers).json()
    assert next(item for item in refreshed["students"] if item["student_id"] == target["student_id"])["status"] == "reminded"


def test_tasks_create_join_leave_and_progress(env) -> None:
    client = env
    _, headers, cls, members = setup_class(client)
    student_user, student_headers = members[0]
    today = date.today()
    post_event(client, student_headers, cls["id"], today, minutes=50, cards=50, correct=45)

    created = client.post(
        f"/api/classes/{cls['id']}/tasks", headers=headers,
        json={
            "title": "本周完成 50 道真题", "description": "一起完成",
            "task_type": "practice", "target_value": 50, "target_unit": "questions",
            "deadline": (today + timedelta(days=3)).isoformat(), "points": 320,
        },
    )
    assert created.status_code == 201, created.text
    task = created.json()
    assert task["joined_count"] == 6
    assert task["total_count"] == 6
    assert task["joined"] is True  # 教师视角
    assert task["overall_done"] >= 50

    student_tasks = client.get(f"/api/classes/{cls['id']}/tasks", headers=student_headers)
    assert student_tasks.status_code == 200, student_tasks.text
    item = student_tasks.json()["tasks"][0]
    assert item["joined"] is True
    assert item["my_done"] >= 50

    leave = client.post(f"/api/classes/{cls['id']}/tasks/{task['id']}/leave", headers=student_headers)
    assert leave.status_code == 200, leave.text
    assert leave.json()["joined"] is False
    join = client.post(f"/api/classes/{cls['id']}/tasks/{task['id']}/join", headers=student_headers)
    assert join.status_code == 200, join.text
    assert join.json()["joined"] is True


def test_student_detail_and_feed(env) -> None:
    client = env
    _, headers, cls, members = setup_class(client)
    student_user, student_headers = members[0]
    today = date.today()
    post_event(client, student_headers, cls["id"], today, minutes=60, cards=40, correct=30)

    detail = client.get(f"/api/classes/{cls['id']}/students/{student_user['id']}", headers=headers)
    assert detail.status_code == 200, detail.text
    data = detail.json()
    assert data["name"] == student_user["display_name"]
    assert data["week_minutes"] >= 60
    assert len(data["trend"]) == 7
    assert data["activities"]

    feed = client.get(f"/api/classes/{cls['id']}/feed", headers=student_headers)
    assert feed.status_code == 200, feed.text
    assert any(item["name"] == student_user["display_name"] for item in feed.json()["items"])

    # 非本班教师不可见
    other = register(client, "teacher", "other@ops.demo", "别的老师", "另一学院")
    other_headers = auth(other["token"])
    forbidden = client.get(f"/api/classes/{cls['id']}/dashboard", headers=other_headers)
    assert forbidden.status_code == 404
