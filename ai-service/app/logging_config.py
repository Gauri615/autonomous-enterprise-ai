import json
import logging
from contextvars import ContextVar
from datetime import UTC, datetime
from typing import Any


correlation_id_context: ContextVar[str | None] = ContextVar(
    "correlation_id", default=None
)


class JsonLogFormatter(logging.Formatter):
    _safe_attributes = (
        "http_method",
        "http_path",
        "http_status",
        "duration_ms",
        "error_type",
    )

    def format(self, record: logging.LogRecord) -> str:
        values: dict[str, Any] = {
            "timestamp": datetime.now(UTC).isoformat(),
            "level": record.levelname,
            "logger": record.name,
            "message": record.getMessage(),
            "correlationId": correlation_id_context.get(),
        }
        for attribute in self._safe_attributes:
            if hasattr(record, attribute):
                values[attribute] = getattr(record, attribute)
        return json.dumps(values, separators=(",", ":"), ensure_ascii=True)


def configure_logging(level: str) -> None:
    handler = logging.StreamHandler()
    handler.setFormatter(JsonLogFormatter())
    root = logging.getLogger()
    root.handlers.clear()
    root.addHandler(handler)
    root.setLevel(level)
    logging.getLogger("uvicorn.access").disabled = True
