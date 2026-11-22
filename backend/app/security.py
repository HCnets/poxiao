"""认证与安全工具：PBKDF2 密码哈希、不透明 Bearer 令牌、角色依赖。"""
from __future__ import annotations

import base64
import hashlib
import hmac
import os
import secrets
import sqlite3
from datetime import datetime, timedelta, timezone
from typing import Annotated

from fastapi import Depends, HTTPException, Request, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from .db import get_conn

PBKDF2_ITERATIONS = 260_000
SESSION_TTL_HOURS = int(os.getenv("POXIAO_SESSION_TTL_HOURS", "72"))
_bearer = HTTPBearer(auto_error=False)


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


def iso_utc(moment: datetime | None = None) -> str:
    """统一使用 ``YYYY-MM-DDTHH:MM:SSZ``，便于 SQLite 字符串比较。"""
    moment = moment or utc_now()
    return moment.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def session_expiry() -> str:
    return iso_utc(utc_now() + timedelta(hours=SESSION_TTL_HOURS))


def hash_password(password: str, *, salt: bytes | None = None) -> str:
    """PBKDF2-HMAC-SHA256，每用户独立随机盐。"""
    salt = salt or secrets.token_bytes(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, PBKDF2_ITERATIONS)
    return "pbkdf2_sha256${}${}${}".format(
        PBKDF2_ITERATIONS,
        base64.b64encode(salt).decode("ascii"),
        base64.b64encode(digest).decode("ascii"),
    )


def verify_password(password: str, stored: str) -> bool:
    try:
        algorithm, iterations, salt_b64, digest_b64 = stored.split("$", 3)
        if algorithm != "pbkdf2_sha256":
            return False
        salt = base64.b64decode(salt_b64)
        expected = base64.b64decode(digest_b64)
        actual = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, int(iterations))
    except (ValueError, TypeError):
        return False
    return hmac.compare_digest(actual, expected)


# 用户不存在时也执行一次哈希校验，降低通过响应耗时枚举账号的风险。
DUMMY_PASSWORD_HASH = hash_password("poxiao-timing-placeholder")


def new_token() -> tuple[str, str]:
    """返回 (明文令牌, 指纹)；数据库只保存指纹，泄露数据库也无法直接冒用。"""
    token = "px_" + secrets.token_urlsafe(32)
    return token, token_fingerprint(token)


def token_fingerprint(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def get_current_user(
    request: Request,
    credentials: HTTPAuthorizationCredentials | None = Depends(_bearer),
    conn: sqlite3.Connection = Depends(get_conn),
) -> dict:
    """解析 Bearer 令牌；无效或过期统一返回 401，不区分具体原因。"""
    unauthorized = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="未登录或登录已过期",
        headers={"WWW-Authenticate": "Bearer"},
    )
    if credentials is None or credentials.scheme.lower() != "bearer" or not credentials.credentials:
        raise unauthorized
    row = conn.execute(
        """
        SELECT u.id, u.tenant_id, u.role, u.display_name, u.email, u.created_at,
               t.name AS tenant_name
        FROM sessions s
        JOIN users u ON u.id = s.user_id
        LEFT JOIN tenants t ON t.id = u.tenant_id
        WHERE s.token_hash = ? AND s.expires_at > ?
        """,
        (token_fingerprint(credentials.credentials), iso_utc()),
    ).fetchone()
    if row is None:
        raise unauthorized
    return dict(row)


CurrentUser = Annotated[dict, Depends(get_current_user)]


def require_teacher(user: CurrentUser) -> dict:
    if user["role"] != "teacher":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="仅教师可执行此操作")
    return user


def require_student(user: CurrentUser) -> dict:
    if user["role"] != "student":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="仅学生可执行此操作")
    return user
