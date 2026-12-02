import logging
from dataclasses import dataclass
from datetime import UTC, datetime

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException

from app.schemas import ApiErrorResponse, ApiFieldError


logger = logging.getLogger("app.errors")


@dataclass(frozen=True)
class ServiceError(Exception):
    status_code: int
    error_code: str
    message: str
    field_errors: tuple[ApiFieldError, ...] = ()


def _error_response(
    request: Request,
    status_code: int,
    error_code: str,
    message: str,
    field_errors: tuple[ApiFieldError, ...] = (),
) -> JSONResponse:
    body = ApiErrorResponse(
        timestamp=datetime.now(UTC),
        status=status_code,
        error_code=error_code,
        message=message,
        path=request.url.path,
        correlation_id=getattr(request.state, "correlation_id", None),
        field_errors=list(field_errors),
    )
    return JSONResponse(
        status_code=status_code,
        content=body.model_dump(mode="json", by_alias=True),
    )


def register_exception_handlers(app: FastAPI) -> None:
    @app.exception_handler(ServiceError)
    async def handle_service_error(request: Request, exception: ServiceError) -> JSONResponse:
        return _error_response(
            request,
            exception.status_code,
            exception.error_code,
            exception.message,
            exception.field_errors,
        )

    @app.exception_handler(RequestValidationError)
    async def handle_validation_error(
        request: Request, exception: RequestValidationError
    ) -> JSONResponse:
        fields = tuple(
            ApiFieldError(
                field=".".join(str(part) for part in error["loc"] if part != "body") or "request",
                message="Invalid value.",
            )
            for error in exception.errors()
        )
        return _error_response(
            request,
            400,
            "VALIDATION_FAILED",
            "Request validation failed.",
            fields,
        )

    @app.exception_handler(StarletteHTTPException)
    async def handle_http_error(
        request: Request, exception: StarletteHTTPException
    ) -> JSONResponse:
        mappings = {
            401: ("AUTHENTICATION_REQUIRED", "Service authentication is required."),
            403: ("ACCESS_DENIED", "The request is not permitted."),
            404: ("RESOURCE_NOT_FOUND", "The requested resource was not found."),
            405: ("METHOD_NOT_ALLOWED", "HTTP method is not supported for this resource."),
            413: ("PAYLOAD_TOO_LARGE", "The request payload exceeds the supported size."),
        }
        error_code, message = mappings.get(
            exception.status_code,
            ("REQUEST_REJECTED", "The request could not be completed."),
        )
        return _error_response(request, exception.status_code, error_code, message)

    @app.exception_handler(Exception)
    async def handle_unexpected_error(request: Request, exception: Exception) -> JSONResponse:
        logger.error(
            "unhandled_service_exception",
            extra={"error_type": type(exception).__name__},
        )
        return _error_response(
            request,
            500,
            "INTERNAL_SERVER_ERROR",
            "An unexpected error occurred.",
        )
