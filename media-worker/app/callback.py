"""Синхронный REST-callback в core-service: нарезка готова, забирай метаданные."""

from __future__ import annotations

import httpx
import structlog
from tenacity import retry, stop_after_attempt, wait_exponential

from app.config import settings

log = structlog.get_logger()


@retry(stop=stop_after_attempt(5), wait=wait_exponential(multiplier=0.5, max=8), reraise=True)
async def notify_fragment_ready(payload: dict) -> int:
    url = settings.core_base_url.rstrip("/") + settings.callback_path
    async with httpx.AsyncClient(timeout=10.0) as client:
        response = await client.post(url, json=payload)
        response.raise_for_status()
        log.info("callback_ok", url=url, fragment_id=response.text)
        return response.status_code
