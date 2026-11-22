"""隐私与合规接口模型：保留策略、自助导出/删除、审计查询。

响应中不包含邮箱；自助导出只返回账号自身数据，教师班级导出只返回聚合数据。
"""
from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, Field, field_validator

K_ANONYMITY = 5


class PrivacyPolicyOut(BaseModel):
    retention_days: int
    k_anonymity: int = K_ANONYMITY
    individual_rows_suppressed_below_k: bool = True
    data_categories: list[str] = Field(
        default_factory=lambda: [
            "账号标识（内部 ID、角色、显示名；导出不包含邮箱）",
            "班级成员关系",
            "每日学习汇总计数（分钟、复习卡片数、正确数）",
            "共学目标参与与退出状态",
            "匿名问答内容（仅学生端可见，教师端仅见举报元数据）",
            "教师发布的作业与通知",
            "敏感操作审计记录（不含邮箱、笔记或问答正文）",
        ]
    )
    export_supported: bool = True
    account_deletion_supported: bool = True
    class_deletion_supported: bool = True
    notes: str = (
        "服务端不保存笔记、题目原文或聊天内容；教师端班级报表/趋势/建议中"
        "不包含邮箱、笔记与问答正文，班级人数少于 5 人时隐藏个人明细。"
    )


class RetentionUpdateIn(BaseModel):
    retention_days: int = Field(ge=7, le=3650)


class DeleteAccountIn(BaseModel):
    password: str = Field(min_length=1, max_length=128)
    confirm: str = Field(min_length=1, max_length=16)

    @field_validator("confirm")
    @classmethod
    def _upper(cls, value: str) -> str:
        return value.strip().upper()


class DeleteClassIn(BaseModel):
    confirm: str = Field(min_length=1, max_length=16)

    @field_validator("confirm")
    @classmethod
    def _upper(cls, value: str) -> str:
        return value.strip().upper()


class DeleteResultOut(BaseModel):
    deleted: bool
    target: Literal["account", "class"]
    counts: dict[str, int] = Field(default_factory=dict)


class AuditEntryOut(BaseModel):
    id: int
    action: str
    detail: str
    created_at: str


class AuditListOut(BaseModel):
    entries: list[AuditEntryOut]
    limit: int
    privacy_note: str = "审计记录不包含邮箱、密码、笔记或问答正文"
