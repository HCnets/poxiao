"""请求/响应模型。响应模型同时充当隐私白名单，未声明字段不会被序列化。"""
from __future__ import annotations

import re
from datetime import date
from typing import Literal

from pydantic import BaseModel, Field, field_validator, model_validator

EMAIL_RE = re.compile(r"^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$")
JOIN_CODE_RE = re.compile(r"^[A-Z0-9]{6}$")


class RegisterIn(BaseModel):
    email: str = Field(min_length=3, max_length=254)
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(min_length=1, max_length=40)
    role: Literal["teacher", "student"]
    tenant_name: str | None = Field(default=None, max_length=80)

    @field_validator("email")
    @classmethod
    def _normalize_email(cls, value: str) -> str:
        value = value.strip().lower()
        if not EMAIL_RE.match(value):
            raise ValueError("邮箱格式不正确")
        return value

    @field_validator("display_name")
    @classmethod
    def _clean_display_name(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("昵称不能为空")
        return value

    @field_validator("tenant_name")
    @classmethod
    def _clean_tenant_name(cls, value: str | None) -> str | None:
        if value is None:
            return None
        value = value.strip()
        return value or None


class LoginIn(BaseModel):
    email: str = Field(min_length=3, max_length=254)
    password: str = Field(min_length=1, max_length=128)

    @field_validator("email")
    @classmethod
    def _normalize_email(cls, value: str) -> str:
        return value.strip().lower()


class UserOut(BaseModel):
    id: int
    email: str
    role: Literal["teacher", "student"]
    display_name: str
    tenant_id: int | None
    tenant_name: str | None = None
    created_at: str


class TokenOut(BaseModel):
    token: str
    token_type: str = "bearer"
    expires_at: str
    user: UserOut


class ClassCreateIn(BaseModel):
    name: str = Field(min_length=1, max_length=60)

    @field_validator("name")
    @classmethod
    def _clean_name(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("班级名称不能为空")
        return value


class ClassOut(BaseModel):
    id: int
    name: str
    join_code: str | None = None
    member_count: int = 0
    teacher_name: str | None = None
    created_at: str


class JoinIn(BaseModel):
    join_code: str = Field(pattern=r"^[A-Z0-9]{6}$")

    @field_validator("join_code", mode="before")
    @classmethod
    def _normalize_code(cls, value: str) -> str:
        return value.strip().upper() if isinstance(value, str) else value


class RosterStudent(BaseModel):
    student_id: int
    display_name: str
    total_minutes: int
    active_days: int
    last_active: str | None = None


class EventItem(BaseModel):
    class_id: int = Field(gt=0)
    event_date: date
    minutes: int = Field(ge=0, le=1440)
    cards_reviewed: int = Field(ge=0, le=10_000)
    correct_count: int = Field(ge=0, le=10_000)

    @model_validator(mode="after")
    def _check_correct(self) -> "EventItem":
        if self.correct_count > self.cards_reviewed:
            raise ValueError("correct_count 不能大于 cards_reviewed")
        return self


class EventBatchIn(BaseModel):
    events: list[EventItem] = Field(min_length=1, max_length=366)


class BatchOut(BaseModel):
    accepted: int


class DailyPoint(BaseModel):
    date: date
    minutes: int
    active_students: int


class StudentReportRow(BaseModel):
    student_id: int
    display_name: str
    minutes: int
    cards_reviewed: int
    correct_count: int
    accuracy: float
    active_days: int


class WeeklyReportOut(BaseModel):
    class_id: int
    class_name: str
    week_start: date
    week_end: date
    total_students: int
    active_students: int
    total_minutes: int
    avg_minutes_per_active_student: float
    cards_reviewed: int
    correct_count: int
    review_accuracy: float
    daily: list[DailyPoint]
    students: list[StudentReportRow]
    suppressed: bool
    reason: str | None = None
