"""
FastAPI backend for the Unique DL Facebook Profile Info Viewer.

Endpoints:
- GET  /api/fb/health
- POST /api/fb/profile  (body: {"url": "..."}, optional header: X-FB-Cookie)
- POST /api/fb/batch    (body: {"urls": ["..."]}, max 20 URLs)

Security defaults:
- Never logs X-FB-Cookie headers or cookie values.
- Strict CORS allowlist via ALLOWED_ORIGINS env var.
- 30-min cache keyed by (normalized_url + sha256(cookie)) with optional Redis.
- Rate limits: 10 req/min per IP, 30 req/hr per cookie hash.
"""

from __future__ import annotations

import hashlib
import json
import os
import threading
import time
from collections import deque
from pathlib import Path
from typing import Any, Deque, Dict, List, Optional

from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

from fb_extractor import ExtractorError, FacebookPublicExtractor, normalize_fb_url


def _load_local_dotenv() -> None:
    """Loads KEY=VALUE entries from local .env without overriding existing process env vars."""
    env_path = Path(__file__).resolve().parent / ".env"
    if not env_path.is_file():
        return
    try:
        for raw_line in env_path.read_text(encoding="utf-8").splitlines():
            line = raw_line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, val = line.split("=", 1)
            key = key.strip()
            val = val.strip().strip('"').strip("'")
            if key and key not in os.environ:
                os.environ[key] = val
    except OSError:
        pass


_load_local_dotenv()

CACHE_TTL_SEC = 30 * 60
IP_LIMIT_PER_MIN = 10
COOKIE_LIMIT_PER_HOUR = 30
MAX_BATCH_URLS = 20

app = FastAPI(title="Unique DL — FB Profile Info Viewer API", version="1.0.0")

# Configure ALLOWED_ORIGINS as comma-separated origins (e.g., https://app.example.com).
raw_origins = os.getenv("ALLOWED_ORIGINS", "").strip()
allowed_origins = [o.strip() for o in raw_origins.split(",") if o.strip()]
if allowed_origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=allowed_origins,
        allow_credentials=False,
        allow_methods=["GET", "POST"],
        allow_headers=["Content-Type", "Accept", "X-FB-Cookie"],
    )

extractor = FacebookPublicExtractor(timeout_sec=15.0, max_retries=2)

# Optional Redis cache (falls back cleanly to thread-safe in-memory TTL dict)
_redis_client = None
_redis_url = os.getenv("REDIS_URL", "").strip()
if _redis_url:
    try:
        import redis  # type: ignore

        _redis_client = redis.from_url(_redis_url, decode_responses=True)
        _redis_client.ping()
    except Exception:
        _redis_client = None

_mem_lock = threading.Lock()
_mem_cache: Dict[str, tuple[float, Dict[str, Any]]] = {}
_ip_windows: Dict[str, Deque[float]] = {}
_cookie_windows: Dict[str, Deque[float]] = {}


def _sha256_short(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()[:24]


def _check_rate_limit(client_ip: str, cookie: Optional[str]) -> None:
    now = time.time()
    with _mem_lock:
        ip_q = _ip_windows.setdefault(client_ip, deque())
        while ip_q and now - ip_q[0] > 60.0:
            ip_q.popleft()
        if len(ip_q) >= IP_LIMIT_PER_MIN:
            raise HTTPException(
                status_code=429,
                detail="Rate limit exceeded (10 requests/min per IP). Please try again shortly.",
            )
        ip_q.append(now)

        if cookie:
            c_key = _sha256_short(cookie)
            c_q = _cookie_windows.setdefault(c_key, deque())
            while c_q and now - c_q[0] > 3600.0:
                c_q.popleft()
            if len(c_q) >= COOKIE_LIMIT_PER_HOUR:
                raise HTTPException(
                    status_code=429,
                    detail="Cookie hourly rate limit exceeded (30 requests/hr). Please wait or clear cookie.",
                )
            c_q.append(now)


def _cache_get(key: str) -> Optional[Dict[str, Any]]:
    if _redis_client is not None:
        try:
            raw = _redis_client.get(key)
            if raw:
                return json.loads(raw)
        except Exception:
            pass
    with _mem_lock:
        entry = _mem_cache.get(key)
        if not entry:
            return None
        expires_at, payload = entry
        if time.time() > expires_at:
            _mem_cache.pop(key, None)
            return None
        return payload


def _cache_set(key: str, payload: Dict[str, Any]) -> None:
    if _redis_client is not None:
        try:
            _redis_client.setex(key, CACHE_TTL_SEC, json.dumps(payload))
            return
        except Exception:
            pass
    with _mem_lock:
        _mem_cache[key] = (time.time() + CACHE_TTL_SEC, payload)


class ProfileRequest(BaseModel):
    url: str = Field(..., min_length=3, max_length=1024)


class BatchRequest(BaseModel):
    urls: List[str] = Field(..., min_length=1, max_length=MAX_BATCH_URLS)


def _resolve_cookie(x_fb_cookie: Optional[str]) -> Optional[str]:
    # Per-request header takes precedence; server-wide FB_COOKIE env fallback is optional.
    if x_fb_cookie and x_fb_cookie.strip():
        return x_fb_cookie.strip()
    env_cookie = os.getenv("FB_COOKIE", "").strip()
    return env_cookie or None


def _run_single(raw_url: str, cookie: Optional[str]) -> Dict[str, Any]:
    normalized = normalize_fb_url(raw_url)
    cookie_tag = _sha256_short(cookie) if cookie else "guest"
    cache_key = f"fbp:{normalized}:{cookie_tag}"

    cached = _cache_get(cache_key)
    if cached is not None:
        resp = json.loads(json.dumps(cached))
        resp.setdefault("meta", {})["cached"] = True
        return resp

    result = extractor.extract(normalized, raw_cookie=cookie)
    _cache_set(cache_key, result)
    return result


def _has_server_cookie() -> bool:
    return bool(os.getenv("FB_COOKIE", "").strip())


@app.get("/api/fb/health")
def health() -> Dict[str, Any]:
    return {
        "status": "ok",
        "service": "fb_profile_viewer",
        "cache": "redis" if _redis_client is not None else "memory",
        "max_batch_urls": MAX_BATCH_URLS,
        "server_cookie_configured": _has_server_cookie(),
    }


@app.post("/api/fb/profile")
def fetch_profile(
    body: ProfileRequest,
    request: Request,
    x_fb_cookie: Optional[str] = Header(default=None, alias="X-FB-Cookie"),
) -> Dict[str, Any]:
    cookie = _resolve_cookie(x_fb_cookie)
    client_ip = request.client.host if request.client else "unknown"
    _check_rate_limit(client_ip, cookie)

    try:
        return _run_single(body.url, cookie)
    except ExtractorError as exc:
        if exc.http_status in (400, 429, 504):
            raise HTTPException(status_code=exc.http_status, detail=exc.message) from exc
        # Structured JSON error for profile-level states (not_found, login_required, cookie_invalid)
        return {
            "success": False,
            "reason": exc.reason,
            "message": exc.message,
        }


@app.post("/api/fb/batch")
def fetch_batch(
    body: BatchRequest,
    request: Request,
    x_fb_cookie: Optional[str] = Header(default=None, alias="X-FB-Cookie"),
) -> Dict[str, Any]:
    cookie = _resolve_cookie(x_fb_cookie)
    client_ip = request.client.host if request.client else "unknown"
    _check_rate_limit(client_ip, cookie)

    urls = [u.strip() for u in body.urls if u and u.strip()][:MAX_BATCH_URLS]
    if not urls:
        raise HTTPException(status_code=400, detail="Provide at least one valid Facebook URL.")

    results: List[Dict[str, Any]] = []
    for raw_url in urls:
        try:
            res = _run_single(raw_url, cookie)
        except ExtractorError as exc:
            res = {
                "success": False,
                "reason": exc.reason,
                "message": exc.message,
            }
        results.append({"url": raw_url, "result": res})

    return {
        "success": True,
        "total": len(results),
        "results": results,
    }
