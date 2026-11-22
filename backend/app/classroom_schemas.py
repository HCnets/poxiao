"""D4 班级共学 / 匿名问答 / 教师运营的请求与响应模型。

所有响应模型都是隐私白名单：不包含邮箱、真实姓名、学生内部 ID 或问答题文本
（教师审核接口也只返回举报元数据，不返回问答正文）。
"""
from __future__ import annotations

from datetime import date
from typing import Literal

from pydantic import BaseModel, Field, field_validator

from .schemas import ClassOut

GoalType = Literal["minutes", "tasks"]
QaTargetType = Literal["question", "answer"]
ReportReason = Literal["spam", "abuse", "privacy", "other"]
ModerationAction = Literal["hide", "restore", "delete"]
PostKind = Literal["assignment", "announcement"]

CO_STUDY_PRIVACY_NOTE = "仅展示班级聚合进度，不展示个人明细，也不提供排名"
QA_PRIVACY_NOTE = "问答以匿名代号展示；教师端只看到举报元数据，不展示问答正文"


# ---------------------------------------------------------------------------
# 入班 / 离班
# ---------------------------------------------------------------------------


class JoinOut(ClassOut):
    """加入班级结果。重复加入不会报错，``already_member`` 标记幂等命中。"""

    already_member: bool = False
    tenant_bound: bool = False


class LeaveOut(BaseModel):
    class_id: int
    left: bool = True
    already_left: bool = False
    removed_events: int = 0
    remaining_classes: int = 0


# ---------------------------------------------------------------------------
# 共学目标
# ---------------------------------------------------------------------------


class GoalCreateIn(BaseModel):
    title: str = Field(min_length=1, max_length=60)
    goal_type: GoalType
    target_value: int = Field(ge=1, le=1_000_000)
    period_start: date | None = None

    @field_validator("title")
    @classmethod
    def _clean_title(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("目标标题不能为空")
        return value


class CoStudyGoalOut(BaseModel):
    id: int
    title: str
    goal_type: GoalType
    target_value: int
    period_start: date
    period_end: date
    total_progress: int
    participants: int
    opted_out_count: int
    percent: float
    remaining: int
    days_left: int
    state: Literal["active", "completed", "expired", "closed"]
    opted_out_by_me: bool = False
    privacy_note: str = CO_STUDY_PRIVACY_NOTE


class CoStudyOverviewOut(BaseModel):
    class_id: int
    goals: list[CoStudyGoalOut]
    privacy_note: str = CO_STUDY_PRIVACY_NOTE


class OptOutOut(BaseModel):
    goal_id: int
    opted_out: bool
    already: bool = False


# ---------------------------------------------------------------------------
# 匿名问答
# ---------------------------------------------------------------------------


def _clean_body(value: str) -> str:
    value = value.strip()
    if not value:
        raise ValueError("内容不能为空")
    return value


class QaQuestionIn(BaseModel):
    body: str = Field(min_length=1, max_length=500)

    @field_validator("body")
    @classmethod
    def _clean(cls, value: str) -> str:
        return _clean_body(value)


class QaAnswerIn(BaseModel):
    body: str = Field(min_length=1, max_length=500)

    @field_validator("body")
    @classmethod
    def _clean(cls, value: str) -> str:
        return _clean_body(value)


class QaAnswerOut(BaseModel):
    id: int
    alias: str
    body: str
    created_at: str


class QaQuestionOut(BaseModel):
    id: int
    alias: str
    body: str
    created_at: str
    answers: list[QaAnswerOut] = Field(default_factory=list)


class QaListOut(BaseModel):
    class_id: int
    questions: list[QaQuestionOut]
    privacy_note: str = QA_PRIVACY_NOTE


class QaReportIn(BaseModel):
    reason: ReportReason
    detail: str = Field(default="", max_length=200)

    @field_validator("detail")
    @classmethod
    def _clean_detail(cls, value: str) -> str:
        return value.strip()


class QaReportOut(BaseModel):
    report_id: int
    target_type: QaTargetType
    target_id: int
    status: Literal["open", "resolved"]
    already_reported: bool = False


class QaDeleteOut(BaseModel):
    deleted: bool
    target_type: QaTargetType
    target_id: int


class ModerationActionIn(BaseModel):
    target_type: QaTargetType
    target_id: int = Field(gt=0)
    action: ModerationAction


class ModerationReportRow(BaseModel):
    """举报元数据：不含问答正文、作者、举报人或班级成员姓名。"""

    report_id: int
    target_type: QaTargetType
    target_id: int
    reason: ReportReason
    status: Literal["open", "resolved"]
    report_count: int
    created_at: str


class ModerationOverviewOut(BaseModel):
    class_id: int
    counts: dict[str, int]
    reports: list[ModerationReportRow]
    privacy_note: str = QA_PRIVACY_NOTE


class ModerationResultOut(BaseModel):
    target_type: QaTargetType
    target_id: int
    action: ModerationAction
    status: str
    resolved_reports: int = 0
    privacy_note: str = QA_PRIVACY_NOTE


# ---------------------------------------------------------------------------
# 作业 / 通知
# ---------------------------------------------------------------------------


class PostCreateIn(BaseModel):
    kind: PostKind
    title: str = Field(min_length=1, max_length=80)
    body: str = Field(default="", max_length=2000)
    due_date: date | None = None

    @field_validator("title")
    @classmethod
    def _clean_title(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("标题不能为空")
        return value

    @field_validator("body")
    @classmethod
    def _clean_body(cls, value: str) -> str:
        return value.strip()


class PostOut(BaseModel):
    id: int
    class_id: int
    kind: PostKind
    title: str
    body: str
    due_date: date | None = None
    created_at: str


class PostDeleteOut(BaseModel):
    deleted: bool
    post_id: int


# ---------------------------------------------------------------------------
# 聚合趋势与建议
# ---------------------------------------------------------------------------


class TrendWeekOut(BaseModel):
    week_start: date
    week_end: date
    total_students: int
    active_students: int
    active_rate: float
    total_minutes: int
    avg_minutes_per_active: float
    cards_reviewed: int
    review_accuracy: float
    direction: Literal["up", "down", "flat"]


class ClassTrendsOut(BaseModel):
    class_id: int
    weeks: list[TrendWeekOut]
    aggregate_only: bool = True
    privacy_note: str = "趋势仅基于班级聚合值计算，不含个人明细与排名"


class ReferralBasisOut(BaseModel):
    total_students: int
    active_students: int
    active_rate: float
    total_minutes: int
    avg_minutes_per_active: float
    review_accuracy: float
    weeks_observed: int
    latest_week_start: date


class ReferralSuggestionOut(BaseModel):
    id: str
    level: Literal["positive", "info", "low", "medium", "high"]
    title: str
    detail: str
    action_hint: str


class ReferralOut(BaseModel):
    class_id: int
    generated_at: str
    aggregate_only: bool = True
    basis: ReferralBasisOut
    suggestions: list[ReferralSuggestionOut]
    privacy_note: str = "建议仅依据班级聚合趋势生成，不针对任何个人，不返回个人明细"
