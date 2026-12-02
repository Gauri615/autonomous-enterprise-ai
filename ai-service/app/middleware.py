import logging
import re
import time
from collections import deque
from contextvars import Token
from datetime import UTC, datetime
from uuid import uuid4

from fastapi.responses import JSONResponse

from app.logging_config import correlation_id_context
from app.schemas import ApiErrorResponse


logger = logging.getLogger("app.http")
_VALID_CORRELATION_ID = re.compile(r"[A-Za-z0-9._:-]{1,128}\Z")


def _correlation_id(headers: list[tuple[bytes, bytes]]) -> str:
    candidates = [
        value
        for name, value in headers
        if name.lower() == b"x-correlation-id"
    ]
    if len(candidates) == 1:
        try:
            value = candidates[0].decode("ascii")
        except UnicodeDecodeError:
            value = ""
        if _VALID_CORRELATION_ID.fullmatch(value):
            return value
    return str(uuid4())


class CorrelationAndLoggingMiddleware:
    def __init__(self, app, max_request_bytes: int):
        self.app = app
        self.max_request_bytes = max_request_bytes

    async def __call__(self, scope, receive, send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        correlation_id = _correlation_id(scope.get("headers", []))
        scope.setdefault("state", {})["correlation_id"] = correlation_id
        token: Token[str | None] = correlation_id_context.set(correlation_id)
        status_code = 500
        started = time.perf_counter()

        async def send_with_context(message) -> None:
            nonlocal status_code
            if message["type"] == "http.response.start":
                status_code = message["status"]
                headers = [
                    (name, value)
                    for name, value in message.get("headers", [])
                    if name.lower() != b"x-correlation-id"
                ]
                headers.extend(
                    [
                        (b"x-correlation-id", correlation_id.encode("ascii")),
                        (b"x-content-type-options", b"nosniff"),
                        (b"cache-control", b"no-store"),
                    ]
                )
                message = {**message, "headers": headers}
            await send(message)

        async def replay_receive():
            if request_messages:
                return request_messages.popleft()
            return await receive()

        try:
            request_messages = deque()
            body_size = 0
            while True:
                message = await receive()
                if message["type"] == "http.disconnect":
                    request_messages.append(message)
                    break
                if message["type"] == "http.request":
                    body_size += len(message.get("body", b""))
                    if body_size > self.max_request_bytes:
                        body = ApiErrorResponse(
                            timestamp=datetime.now(UTC),
                            status=413,
                            error_code="PAYLOAD_TOO_LARGE",
                            message="The request payload exceeds the supported size.",
                            path=scope.get("path", "/"),
                            correlation_id=correlation_id,
                            field_errors=[],
                        )
                        response = JSONResponse(
                            status_code=413,
                            content=body.model_dump(mode="json", by_alias=True),
                        )
                        await response(scope, replay_receive, send_with_context)
                        return
                    request_messages.append(message)
                    if not message.get("more_body", False):
                        break
            await self.app(scope, replay_receive, send_with_context)
        finally:
            logger.info(
                "http_request_completed",
                extra={
                    "http_method": scope.get("method"),
                    "http_path": scope.get("path"),
                    "http_status": status_code,
                    "duration_ms": round((time.perf_counter() - started) * 1000, 2),
                },
            )
            correlation_id_context.reset(token)
