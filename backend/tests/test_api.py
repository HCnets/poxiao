"""教师端 API 测试：鉴权、租户隔离、事件校验、k 匿名与幂等。"""
from __future__ import annotations

import re
from datetime import date, timedelta

import pytest
from fastapi.testclient import TestClient

from app.main import create_app

PASSWORD = "Poxiao#2026"
SUPPRESSED_REASON = "少于 5 人，按隐私规则不展示个人明细"


@pytest.fixture()
def client(tmp_path):
    """每个测试独立 SQLite 文件，互不污染。"""
    with TestClient(create_app(tmp_path / "test.db")) as test_client:
        yield test_client


def register(client: TestClient, role: str, email: str, display_name: str,
             tenant_name: str | None = None) -> dict:
    payload = {
        "email": email,
        "password": PASSWORD,
        "display_name": display_name,
        "role": role,
    }
    if tenant_name is not None:
        payload["tenant_name"] = tenant_name
    response = client.post("/api/auth/register", json=payload)
    assert response.status_code == 201, response.text
    return response.json()


def auth(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def new_teacher(client: TestClient, email: str, tenant_name: str,
                display_name: str = "测试老师") -> tuple[dict, dict]:
    data = register(client, "teacher", email, display_name, tenant_name)
    return data["user"], auth(data["token"])


def create_class(client: TestClient, teacher_headers: dict, name: str = "算法班") -> dict:
    response = client.post("/api/classes", json={"name": name}, headers=teacher_headers)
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
    response = client.post(
        "/api/events/batch",
        headers=headers,
        json={"events": [{
            "class_id": class_id,
            "event_date": event_date.isoformat(),
            "minutes": minutes,
            "cards_reviewed": cards,
            "correct_count": correct,
        }]},
    )
    assert response.status_code == 200, response.text
    return response.json()


def week_report(client: TestClient, teacher_headers: dict, class_id: int,
                week_start: date) -> dict:
    response = client.get(
        f"/api/classes/{class_id}/weekly-report",
        params={"week_start": week_start.isoformat()},
        headers=teacher_headers,
    )
    assert response.status_code == 200, response.text
    return response.json()


def test_register_login_and_me(client: TestClient) -> None:
    data = register(client, "teacher", "t1@example.com", "王老师", "演示学校")
    assert data["token"]
    assert data["user"]["role"] == "teacher"
    assert data["user"]["tenant_id"] is not None
    assert data["user"]["tenant_name"] == "演示学校"
    assert "password_hash" not in data["user"]

    me = client.get("/api/me", headers=auth(data["token"]))
    assert me.status_code == 200
    assert me.json()["email"] == "t1@example.com"

    login = client.post("/api/auth/login",
                        json={"email": "T1@Example.com", "password": PASSWORD})
    assert login.status_code == 200
    assert login.json()["user"]["email"] == "t1@example.com"
    assert login.json()["token"]

    bad = client.post("/api/auth/login",
                      json={"email": "t1@example.com", "password": "wrong-password"})
    assert bad.status_code == 401
    assert client.get("/api/me").status_code == 401
    assert client.get("/api/me", headers=auth("px_not-a-real-token")).status_code == 401

    duplicate = client.post("/api/auth/register", json={
        "email": "T1@example.com", "password": PASSWORD,
        "display_name": "重复", "role": "teacher",
    })
    assert duplicate.status_code == 409


def test_class_join_roster_and_role_scoped_listing(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    assert re.fullmatch(r"[A-Z0-9]{6}", cls["join_code"])

    student, student_headers = add_student(
        client, cls["join_code"], "s1@example.com", "学生甲")

    classes = client.get("/api/classes", headers=student_headers).json()
    assert [item["id"] for item in classes] == [cls["id"]]
    assert classes[0]["join_code"] is None  # 学生端不下发加入码

    teacher_classes = client.get("/api/classes", headers=teacher_headers).json()
    assert teacher_classes[0]["join_code"] == cls["join_code"]
    assert teacher_classes[0]["member_count"] == 1

    roster = client.get(f"/api/classes/{cls['id']}/roster", headers=teacher_headers)
    assert roster.status_code == 200
    rows = roster.json()
    assert len(rows) == 1
    assert rows[0]["student_id"] == student["id"]
    assert rows[0]["display_name"] == "学生甲"
    assert rows[0]["total_minutes"] == 0
    assert "@" not in roster.text

    invalid = client.post("/api/classes/join", json={"join_code": "ZZZZZZ"},
                          headers=student_headers)
    assert invalid.status_code == 404


def test_teacher_only_endpoints(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    _, student_headers = add_student(client, cls["join_code"], "s1@example.com", "学生甲")
    monday = date.today() - timedelta(days=date.today().weekday())

    assert client.post("/api/classes", json={"name": "x"},
                       headers=student_headers).status_code == 403
    assert client.get(f"/api/classes/{cls['id']}/roster",
                      headers=student_headers).status_code == 403
    assert client.get(f"/api/classes/{cls['id']}/weekly-report",
                      params={"week_start": monday.isoformat()},
                      headers=student_headers).status_code == 403
    assert client.post("/api/classes", json={"name": "x"}).status_code == 401
    assert client.get("/api/classes", headers=student_headers).status_code == 200


def test_tenant_isolation(client: TestClient) -> None:
    _, headers_a = new_teacher(client, "a@example.com", "学校A", "甲老师")
    _, headers_b = new_teacher(client, "b@example.com", "学校B", "乙老师")
    class_a = create_class(client, headers_a, "A 班")
    class_b = create_class(client, headers_b, "B 班")
    monday = date.today() - timedelta(days=date.today().weekday())

    assert [c["id"] for c in client.get("/api/classes", headers=headers_a).json()] == [class_a["id"]]
    assert [c["id"] for c in client.get("/api/classes", headers=headers_b).json()] == [class_b["id"]]
    assert client.get(f"/api/classes/{class_b['id']}/roster", headers=headers_a).status_code == 404
    assert client.get(f"/api/classes/{class_a['id']}/roster", headers=headers_b).status_code == 404
    assert client.get(
        f"/api/classes/{class_b['id']}/weekly-report",
        params={"week_start": monday.isoformat()}, headers=headers_a,
    ).status_code == 404

    _, student_headers = add_student(client, class_a["join_code"], "s1@example.com", "学生甲")
    cross_join = client.post("/api/classes/join", json={"join_code": class_b["join_code"]},
                             headers=student_headers)
    assert cross_join.status_code == 404
    cross_event = client.post("/api/events/batch", headers=student_headers, json={"events": [{
        "class_id": class_b["id"], "event_date": date.today().isoformat(),
        "minutes": 20, "cards_reviewed": 10, "correct_count": 8,
    }]})
    assert cross_event.status_code == 403


def test_event_ingest_validation(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    class_one = create_class(client, teacher_headers, "一班")
    class_two = create_class(client, teacher_headers, "二班")
    _, student_headers = add_student(
        client, class_one["join_code"], "s1@example.com", "学生甲")
    today = date.today()

    bad_batches = [
        {"events": []},
        {"events": [{"class_id": class_one["id"], "event_date": today.isoformat(),
                     "minutes": 30, "cards_reviewed": 5, "correct_count": 6}]},
        {"events": [{"class_id": class_one["id"], "event_date": today.isoformat(),
                     "minutes": -1, "cards_reviewed": 5, "correct_count": 4}]},
        {"events": [{"class_id": class_one["id"], "event_date": today.isoformat(),
                     "minutes": 1441, "cards_reviewed": 5, "correct_count": 4}]},
        {"events": [{"class_id": class_one["id"], "event_date": today.isoformat(),
                     "minutes": 30, "cards_reviewed": -2, "correct_count": 0}]},
        {"events": [{"class_id": class_one["id"], "minutes": 30,
                     "cards_reviewed": 5, "correct_count": 4}]},
    ]
    for payload in bad_batches:
        response = client.post("/api/events/batch", json=payload, headers=student_headers)
        assert response.status_code == 422, response.text

    not_member = client.post("/api/events/batch", headers=student_headers, json={"events": [{
        "class_id": class_two["id"], "event_date": today.isoformat(),
        "minutes": 30, "cards_reviewed": 10, "correct_count": 8,
    }]})
    assert not_member.status_code == 403

    future = (today + timedelta(days=10)).isoformat()
    future_response = client.post("/api/events/batch", headers=student_headers, json={"events": [{
        "class_id": class_one["id"], "event_date": future,
        "minutes": 30, "cards_reviewed": 10, "correct_count": 8,
    }]})
    assert future_response.status_code == 422

    teacher_ingest = client.post("/api/events/batch", headers=teacher_headers, json={"events": [{
        "class_id": class_one["id"], "event_date": today.isoformat(),
        "minutes": 30, "cards_reviewed": 10, "correct_count": 8,
    }]})
    assert teacher_ingest.status_code == 403

    assert post_event(client, student_headers, class_one["id"], today) == {"accepted": 1}


def test_event_upsert_is_idempotent(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    _, student_headers = add_student(client, cls["join_code"], "s1@example.com", "学生甲")
    day = date.today() - timedelta(days=1)

    post_event(client, student_headers, cls["id"], day, minutes=30, cards=40, correct=30)
    post_event(client, student_headers, cls["id"], day, minutes=45, cards=50, correct=40)

    report = week_report(client, teacher_headers, cls["id"], day)
    assert report["total_students"] == 1
    assert report["active_students"] == 1
    assert report["total_minutes"] == 45
    assert report["cards_reviewed"] == 50
    assert report["correct_count"] == 40
    assert report["daily"][0]["minutes"] == 45

    roster = client.get(f"/api/classes/{cls['id']}/roster", headers=teacher_headers).json()
    assert roster[0]["total_minutes"] == 45
    assert roster[0]["active_days"] == 1


def test_weekly_report_aggregates(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    _, s1 = add_student(client, cls["join_code"], "s1@example.com", "学生甲")
    _, s2 = add_student(client, cls["join_code"], "s2@example.com", "学生乙")
    day1 = date.today() - timedelta(days=3)
    day2 = day1 + timedelta(days=1)

    post_event(client, s1, cls["id"], day1, minutes=30, cards=40, correct=30)
    post_event(client, s1, cls["id"], day2, minutes=20, cards=20, correct=10)
    post_event(client, s2, cls["id"], day2, minutes=50, cards=60, correct=50)

    report = week_report(client, teacher_headers, cls["id"], day1)
    assert report["total_students"] == 2
    assert report["active_students"] == 2
    assert report["total_minutes"] == 100
    assert report["avg_minutes_per_active_student"] == 50.0
    assert report["cards_reviewed"] == 120
    assert report["correct_count"] == 90
    assert report["review_accuracy"] == 0.75
    assert len(report["daily"]) == 7
    assert [point["date"] for point in report["daily"]] == [
        (day1 + timedelta(days=offset)).isoformat() for offset in range(7)
    ]
    assert [point["minutes"] for point in report["daily"]] == [30, 70, 0, 0, 0, 0, 0]
    assert report["daily"][1]["active_students"] == 2
    assert report["suppressed"] is True  # 2 人班级仍返回聚合值，但不返回明细
    assert report["students"] == []


def test_k_anonymity_suppression_below_five(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    day = date.today()
    for index in range(4):
        _, headers = add_student(
            client, cls["join_code"], f"s{index}@example.com", f"学生{index}")
        post_event(client, headers, cls["id"], day, minutes=15, cards=10, correct=8)

    report = week_report(client, teacher_headers, cls["id"], day)
    assert report["total_students"] == 4
    assert report["active_students"] == 4
    assert report["total_minutes"] == 60
    assert report["suppressed"] is True
    assert report["students"] == []
    assert report["reason"] == SUPPRESSED_REASON


def test_k_anonymity_rows_at_six(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    day = date.today()
    for index in range(6):
        _, headers = add_student(
            client, cls["join_code"], f"s{index}@example.com", f"学生{index}")
        post_event(client, headers, cls["id"], day, minutes=10 + index,
                   cards=20, correct=16)

    report = week_report(client, teacher_headers, cls["id"], day)
    assert report["suppressed"] is False
    assert report["reason"] is None
    assert report["total_students"] == 6
    assert len(report["students"]) == 6
    assert sum(row["minutes"] for row in report["students"]) == report["total_minutes"]
    assert all(row["accuracy"] == 0.8 for row in report["students"])
    assert "@" not in str(report["students"])


def test_no_email_leakage(client: TestClient) -> None:
    _, teacher_headers = new_teacher(client, "teacher@example.com", "学校A")
    cls = create_class(client, teacher_headers)
    day = date.today()
    for index in range(5):
        _, headers = add_student(
            client, cls["join_code"], f"private{index}@example.com", f"学生{index}")
        post_event(client, headers, cls["id"], day, minutes=20, cards=10, correct=8)

    roster = client.get(f"/api/classes/{cls['id']}/roster", headers=teacher_headers)
    report = client.get(
        f"/api/classes/{cls['id']}/weekly-report",
        params={"week_start": day.isoformat()}, headers=teacher_headers,
    )
    for response in (roster, report):
        assert response.status_code == 200
        assert "@" not in response.text
        assert "private" not in response.text
        assert "password" not in response.text


def test_dashboard_and_health(client: TestClient) -> None:
    assert client.get("/api/health").json()["status"] == "ok"
    root = client.get("/", follow_redirects=False)
    assert root.status_code in (302, 307)
    assert root.headers["location"] == "/static/report.html"
    page = client.get("/static/report.html")
    assert page.status_code == 200
    assert "南工破晓" in page.text
    assert "cdn." not in page.text.lower()
