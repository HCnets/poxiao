"""D4 教师任务 / 学情预警 / 排行 / 学生详情的请求与响应模型。"""
from __future__ import annotations

from datetime import date
from typing import Literal

from pydantic import BaseModel, Field, field_validator


class TaskCreateIn(BaseModel):
    title: str = Field(min_length=1, max_length=80)
    description: str = Field(default="", max_length=500)
    task_type: Literal["practice", "wrong", "focus", "custom"] = "practice"
    target_value: int = Field(gt=0, le=10000)
    target_unit: Literal["questions", "minutes"] = "questions"
    deadline: date
    points: int = Field(default=0, ge=0, le=100000)
    audience: Literal["all", "selected"] = "all"
    student_ids: list[int] = Field(default_factory=list, max_length=500)

    @field_validator("title")
    @classmethod
    def _clean_title(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("任务标题不能为空")
        return value


class TaskOut(BaseModel):
    id: int
    class_id: int
    title: str
    description: str
    task_type: str
    target_value: int
    target_unit: str
    deadline: date
    status: str
    points: int
    joined_count: int
    total_count: int
    overall_done: int
    overall_total: int
    my_done: int
    my_total: int
    joined: bool
    days_left: int
    rules: list[str]


class TaskListOut(BaseModel):
    class_id: int
    tasks: list[TaskOut]
    privacy_note: str = "只展示任务完成计数，不展示答题原文。"


class RankingMemberOut(BaseModel):
    student_id: int
    display_name: str
    minutes: int
    completion_percent: int
    is_me: bool


class RankingOut(BaseModel):
    class_id: int
    range: Literal["week", "all"]
    member_count: int
    my_rank: int
    members: list[RankingMemberOut]
    updated_at: str


class WarningStudentOut(BaseModel):
    student_id: int
    display_name: str
    risk: Literal["high", "medium", "low"]
    reason: str
    last_active: str | None = None
    mastery: int
    week_minutes: int = 0
    wrong_count: int = 0
    completion: int = 0
    activities: list[StudentActivityOut] = Field(default_factory=list)
    weak_points: list[StudentWeakPointOut] = Field(default_factory=list)
    trend: list[TrendPointOut] = Field(default_factory=list)
    trend30: list[TrendPointOut] = Field(default_factory=list)
    trend90: list[TrendPointOut] = Field(default_factory=list)
    status: Literal["pending", "reminded", "handled", "none"]


class WarningListOut(BaseModel):
    class_id: int
    total: int
    high: int
    medium: int
    low: int
    students: list[WarningStudentOut]


class WarningActionIn(BaseModel):
    status: Literal["pending", "reminded", "handled", "none"]


class WarningBatchIn(BaseModel):
    student_ids: list[int] = Field(min_length=1, max_length=500)
    status: Literal["pending", "reminded", "handled", "none"] = "reminded"


class WarningActionResultOut(BaseModel):
    updated: int


class TrendPointOut(BaseModel):
    label: str
    value: int


class RecentSubmissionOut(BaseModel):
    student_id: int
    name: str
    title: str
    time: str


class TeacherDashboardOut(BaseModel):
    class_id: int
    teacher_name: str
    college: str
    class_name: str
    student_count: int
    active_today: int
    active_rate: float
    mastery: int
    warning_count: int
    trend: list[TrendPointOut]
    trend30: list[TrendPointOut] = Field(default_factory=list)
    recent_submissions: list[RecentSubmissionOut]
    announcement: str
    announcement_date: str


class StudentActivityOut(BaseModel):
    text: str
    time: str
    kind: str


class StudentWeakPointOut(BaseModel):
    name: str
    mastery: int


class StudentDetailOut(BaseModel):
    student_id: int
    name: str
    student_no: str
    class_name: str
    week_minutes: int
    mastery: int
    wrong_count: int
    completion: int
    activities: list[StudentActivityOut]
    weak_points: list[StudentWeakPointOut]
    trend: list[TrendPointOut]


class FeedItemOut(BaseModel):
    name: str
    action: str
    target: str
    course: str
    time: str
    likes: int
    comments: int
    type: Literal["task", "wrong", "note", "streak"]


class FeedOut(BaseModel):
    class_id: int
    items: list[FeedItemOut]


WarningStudentOut.model_rebuild()
