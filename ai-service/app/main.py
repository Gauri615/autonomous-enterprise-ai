from fastapi import FastAPI

from app.api import router
from app.config import Settings, get_settings
from app.errors import register_exception_handlers
from app.llm.factory import create_llm_provider
from app.logging_config import configure_logging
from app.middleware import CorrelationAndLoggingMiddleware
from app.workflows.service import AnalysisOrchestrator


def create_app(settings: Settings | None = None) -> FastAPI:
    service_settings = settings or get_settings()
    configure_logging(service_settings.log_level)

    application = FastAPI(
        title="Autonomous Enterprise AI Service",
        version="0.1.0",
        docs_url=None,
        redoc_url=None,
        openapi_url=None,
    )
    provider = create_llm_provider(service_settings)
    application.state.settings = service_settings
    application.state.llm_provider = provider
    application.state.orchestrator = AnalysisOrchestrator(service_settings, provider)
    application.add_middleware(
        CorrelationAndLoggingMiddleware,
        max_request_bytes=service_settings.max_request_bytes,
    )
    application.include_router(router)
    register_exception_handlers(application)
    return application


app = create_app()
