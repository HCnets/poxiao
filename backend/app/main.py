"""FastAPI 应用入口与演示级中间件（体积限制、进程内限流、localhost CORS）。"""
from __future__ import annotations

import os
import threading
import time
from collections import defaultdict, deque
from contextlib import asynccontextmanager
from pathlib import Path
from typing import AsyncIterator

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, RedirectResponse
from fastapi.staticfiles import StaticFiles
from starlette.middleware.base import BaseHTTPMiddleware

from .api import router
from .classroom_api import router as classroom_router
from .ops_api import router as ops_router
from .db import DEFAULT_DB_PATH, init_db
from .privacy_api import router as privacy_router

BASE_DIR = Path(__file__).resolve().parent.parent
STATIC_DIR = BASE_DIR / "static"
MAX_BODY_BYTES = 1024 * 1024  # 1 MiB
# 仅允许本机来源，满足本地演示 + App 调试；生产环境需收紧为明确域名。
LOCAL_ORIGIN_REGEX = r"^https?://(localhost|127\.0\.0\.1|\[::1\])(:\d+)?$"


class RequestSizeLimitMiddleware(BaseHTTPMiddleware):
    """按 Content-Length 快速拒绝超大请求（分块传输由各接口的字段上限兜底）。"""

    def __init__(self, app, max_bytes: int = MAX_BODY_BYTES) -> None:
        super().__init__(app)
        self.max_bytes = max_bytes

    async def dispatch(self, request: Request, call_next):
        raw = request.headers.get("content-length")
        if raw:
            try:
                too_large = int(raw) > self.max_bytes
            except ValueError:
                return JSONResponse({"detail": "非法的 Content-Length"}, status_code=400)
            if too_large:
                return JSONResponse({"detail": "请求体过大"}, status_code=413)
        return await call_next(request)


class LocalRateLimitMiddleware(BaseHTTPMiddleware):
    """进程内滑动窗口限流占位实现；生产环境应替换为 Redis / API 网关。"""

    def __init__(self, app, limit: int = 240, window_seconds: float = 60.0) -> None:
        super().__init__(app)
        self.limit = limit
        self.window = window_seconds
        self.hits: dict[str, deque[float]] = defaultdict(deque)
        self.lock = threading.Lock()

    async def dispatch(self, request: Request, call_next):
        if request.url.path.startswith("/api/"):
            client = request.client.host if request.client else "unknown"
            now = time.monotonic()
            with self.lock:
                bucket = self.hits[client]
                while bucket and now - bucket[0] > self.window:
                    bucket.popleft()
                if len(bucket) >= self.limit:
                    return JSONResponse({"detail": "请求过于频繁，请稍后再试"}, status_code=429)
                bucket.append(now)
                if len(self.hits) > 4096:  # 防止演示服务长期运行导致 IP 表无限增长
                    stale = [ip for ip, q in self.hits.items()
                             if not q or now - q[-1] > self.window]
                    for ip in stale:
                        self.hits.pop(ip, None)
        return await call_next(request)


@asynccontextmanager
async def _lifespan(app: FastAPI) -> AsyncIterator[None]:
    init_db(app.state.db_path)
    yield


def create_app(db_path: str | Path | None = None) -> FastAPI:
    """应用工厂；测试可传入临时数据库路径，避免污染本地数据。"""
    app = FastAPI(
        title="南工破晓 · 教师端 API",
        description="班级学习数据聚合服务（本地演示，仅保存每日汇总计数）",
        version="0.1.0",
        lifespan=_lifespan,
    )
    env_path = os.getenv("POXIAO_DB")
    app.state.db_path = Path(db_path) if db_path else Path(env_path) if env_path else DEFAULT_DB_PATH

    app.add_middleware(RequestSizeLimitMiddleware)
    app.add_middleware(LocalRateLimitMiddleware)
    app.add_middleware(
        CORSMiddleware,
        allow_origin_regex=LOCAL_ORIGIN_REGEX,
        allow_credentials=False,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["Authorization", "Content-Type"],
    )
    app.include_router(router)
    app.include_router(classroom_router)
    app.include_router(ops_router)
    app.include_router(privacy_router)

    if STATIC_DIR.is_dir():
        app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")

    @app.get("/", include_in_schema=False)
    def index() -> RedirectResponse:
        return RedirectResponse(url="/static/report.html")

    @app.get("/api/health", tags=["meta"])
    def health() -> dict[str, str]:
        return {"status": "ok", "service": "poxiao-teacher-backend"}

    return app


app = create_app()
