import asyncio

from app.config import Settings
from app.errors import ServiceError
from app.llm.provider import LLMProvider
from app.retrieval.java_adapter import JavaKnowledgeRetrievalAdapter
from app.schemas import AnalysisRequest, AnalysisResponse
from app.workflows.graph import build_analysis_graph


class AnalysisOrchestrator:
    def __init__(self, settings: Settings, provider: LLMProvider) -> None:
        self._settings = settings
        self._provider = provider
        self._retrieval_adapter = JavaKnowledgeRetrievalAdapter()
        self._graph = build_analysis_graph(provider, settings.llm_timeout_seconds)

    async def run(
        self,
        request: AnalysisRequest,
        correlation_id: str | None,
    ) -> AnalysisResponse:
        references = self._retrieval_adapter.adapt(request.retrieved_sources)
        initial_state = {
            "request": request,
            "correlation_id": correlation_id,
            "references": references,
        }
        try:
            async with asyncio.timeout(self._settings.workflow_timeout_seconds):
                state = await self._graph.ainvoke(
                    initial_state,
                    config={"recursion_limit": self._settings.graph_max_steps},
                )
        except TimeoutError:
            raise ServiceError(
                504,
                "AI_WORKFLOW_TIMEOUT",
                "The analysis exceeded its execution deadline.",
            ) from None

        failure = state.get("failure")
        if failure is not None:
            self._raise_failure(failure)
        response = state.get("response")
        if response is None:
            raise ServiceError(
                502,
                "INVALID_MODEL_OUTPUT",
                "The analysis result could not be validated.",
            )
        return response

    @staticmethod
    def _raise_failure(failure: str) -> None:
        errors = {
            "provider_unavailable": (
                503,
                "LLM_PROVIDER_UNAVAILABLE",
                "The language-model provider is unavailable.",
            ),
            "provider_timeout": (
                504,
                "LLM_PROVIDER_TIMEOUT",
                "The language-model provider exceeded its deadline.",
            ),
            "invalid_model_output": (
                502,
                "INVALID_MODEL_OUTPUT",
                "The generated result could not be validated.",
            ),
        }
        status_code, error_code, message = errors.get(
            failure,
            (502, "INVALID_MODEL_OUTPUT", "The generated result could not be validated."),
        )
        raise ServiceError(status_code, error_code, message)
