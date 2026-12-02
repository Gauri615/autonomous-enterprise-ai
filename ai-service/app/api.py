from fastapi import APIRouter, Depends, Request
from fastapi.responses import JSONResponse

from app.schemas import (
    AnalysisRequest,
    AnalysisResponse,
    ApiMeta,
    ApiResponse,
    ReadinessResponse,
)
from app.security import require_backend_service


router = APIRouter()


@router.get("/health/live")
async def liveness() -> dict[str, str]:
    return {"status": "alive"}


@router.get("/health/ready", response_model=ReadinessResponse)
async def readiness(request: Request) -> JSONResponse:
    settings = request.app.state.settings
    provider_ready = request.app.state.llm_provider.is_ready
    auth_ready = settings.service_token is not None
    checks = {
        "serviceAuthenticationConfigured": auth_ready,
        "llmProviderConfigured": provider_ready,
    }
    result = ReadinessResponse(
        status="ready" if all(checks.values()) else "not_ready",
        checks=checks,
    )
    return JSONResponse(
        status_code=200 if result.status == "ready" else 503,
        content=result.model_dump(mode="json", by_alias=True),
    )


@router.post(
    "/internal/v1/analysis",
    response_model=ApiResponse[AnalysisResponse],
    dependencies=[Depends(require_backend_service)],
)
async def analyze(
    body: AnalysisRequest,
    request: Request,
) -> ApiResponse[AnalysisResponse]:
    result = await request.app.state.orchestrator.run(
        body,
        correlation_id=request.state.correlation_id,
    )
    return ApiResponse(
        data=result,
        meta=ApiMeta(correlation_id=request.state.correlation_id),
    )
