"""SQLite 连接与迁移入口（标准库 sqlite3，避免引入重型 ORM）。"""
from __future__ import annotations

import sqlite3
from contextlib import closing
from pathlib import Path
from typing import Iterator

from fastapi import Request

from .migrations import LATEST_SCHEMA_VERSION, current_version, migrate

DEFAULT_DB_PATH = Path(__file__).resolve().parent.parent / "data" / "poxiao.db"
DEFAULT_RETENTION_DAYS = 365


def connect(db_path: str | Path) -> sqlite3.Connection:
    """打开一个 SQLite 连接；调用方负责关闭。"""
    path = Path(db_path)
    path.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(str(path), timeout=10.0, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.execute("PRAGMA journal_mode = WAL")
    conn.execute("PRAGMA busy_timeout = 5000")
    return conn


def init_db(db_path: str | Path) -> None:
    """自动创建数据库文件并执行版本化迁移（幂等，不删除既有数据）。"""
    with closing(connect(db_path)) as conn:
        migrate(conn)


def schema_version(db_path: str | Path) -> int:
    """返回数据库当前 schema 版本，供健康检查/运维脚本使用。"""
    with closing(connect(db_path)) as conn:
        return current_version(conn)


def get_conn(request: Request) -> Iterator[sqlite3.Connection]:
    """FastAPI 依赖：每个请求一条连接，响应结束后关闭。"""
    conn = connect(request.app.state.db_path)
    try:
        yield conn
    finally:
        conn.close()


__all__ = [
    "DEFAULT_DB_PATH",
    "DEFAULT_RETENTION_DAYS",
    "LATEST_SCHEMA_VERSION",
    "connect",
    "get_conn",
    "init_db",
    "schema_version",
]
