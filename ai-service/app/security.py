import secrets

from fastapi import Header, Request

from app.errors import ServiceError


async def require_backend_service(
    request: Request,
    authorization: str | None = Header(default=None, alias="Authorization"),
) -> None:
    configured_token = request.app.state.settings.service_token
    if configured_token is None:
        raise ServiceError(
            503,
            "SERVICE_AUTH_NOT_CONFIGURED",
            "Service authentication is not configured.",
        )
    if authorization is None:
        raise ServiceError(
            401,
            "AUTHENTICATION_REQUIRED",
            "Service authentication is required.",
        )

    scheme, separator, supplied_token = authorization.partition(" ")
    if (
        not separator
        or scheme.lower() != "bearer"
        or not secrets.compare_digest(
            supplied_token.encode("utf-8"),
            configured_token.get_secret_value().encode("utf-8"),
        )
    ):
        raise ServiceError(
            401,
            "AUTHENTICATION_REQUIRED",
            "Service authentication is required.",
        )
