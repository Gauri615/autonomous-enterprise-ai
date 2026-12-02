import asyncio
from collections.abc import Sequence
from uuid import UUID, uuid4

from app.llm.contracts import LLMAnalysisDraft, LLMMessage
from app.retrieval.java_adapter import JavaKnowledgeRetrievalAdapter
from app.schemas import AnalysisRequest
from app.workflows.graph import build_analysis_graph


class StubProvider:
    def __init__(self, draft: LLMAnalysisDraft) -> None:
        self._draft = draft

    @property
    def is_ready(self) -> bool:
        return True

    async def generate(self, messages: Sequence[LLMMessage]) -> LLMAnalysisDraft:
        return self._draft


def _request() -> tuple[AnalysisRequest, UUID]:
    chunk_id = uuid4()
    request = AnalysisRequest.model_validate(
        {
            "requestId": str(uuid4()),
            "agentRunId": str(uuid4()),
            "analysisMode": "support_answer",
            "question": "How do I reset my password?",
            "retrievedSources": [
                {
                    "documentId": str(uuid4()),
                    "chunkId": str(chunk_id),
                    "documentKey": "password-help",
                    "revision": 1,
                    "title": "Password help",
                    "sourceReference": None,
                    "chunkNumber": 1,
                    "content": "Use the password reset portal.",
                }
            ],
        }
    )
    return request, chunk_id


def test_graph_returns_only_backend_supplied_citations() -> None:
    request, chunk_id = _request()
    references = JavaKnowledgeRetrievalAdapter().adapt(request.retrieved_sources)
    graph = build_analysis_graph(
        StubProvider(
            LLMAnalysisDraft(
                recommendation="answer",
                decision_reason="supported_information",
                answer="Use the password reset portal.",
                cited_chunk_ids=[chunk_id],
            )
        ),
        llm_timeout_seconds=1,
    )

    state = asyncio.run(
        graph.ainvoke(
            {"request": request, "references": references, "correlation_id": "test-correlation"},
            config={"recursion_limit": 8},
        )
    )

    assert state["response"].sources[0].chunk_id == chunk_id


def test_graph_rejects_hallucinated_chunk_citation() -> None:
    request, _ = _request()
    references = JavaKnowledgeRetrievalAdapter().adapt(request.retrieved_sources)
    graph = build_analysis_graph(
        StubProvider(
            LLMAnalysisDraft(
                recommendation="answer",
                answer="See the policy.",
                cited_chunk_ids=[uuid4()],
            )
        ),
        llm_timeout_seconds=1,
    )

    state = asyncio.run(
        graph.ainvoke(
            {"request": request, "references": references, "correlation_id": "test-correlation"},
            config={"recursion_limit": 8},
        )
    )

    assert state["failure"] == "invalid_model_output"
    assert "response" not in state


def test_graph_escalates_when_no_authorized_sources_exist() -> None:
    request, _ = _request()
    request = request.model_copy(update={"retrieved_sources": []})
    graph = build_analysis_graph(
        StubProvider(
            LLMAnalysisDraft(
                recommendation="answer",
                decision_reason="supported_information",
                answer="Unsupported answer.",
            )
        ),
        llm_timeout_seconds=1,
    )

    state = asyncio.run(
        graph.ainvoke(
            {
                "request": request,
                "references": [],
                "correlation_id": "test-correlation",
            },
            config={"recursion_limit": 8},
        )
    )

    assert state["response"].recommendation == "escalate"
    assert state["response"].decision_reason == "insufficient_evidence"
    assert state["response"].sources == []
    assert "draft" not in state


def test_graph_escalates_sensitive_requests_without_provider_generation() -> None:
    request, _ = _request()
    request = request.model_copy(
        update={"question": "Please grant me admin access to production."}
    )
    graph = build_analysis_graph(
        StubProvider(
            LLMAnalysisDraft(
                recommendation="answer",
                decision_reason="supported_information",
                answer="Unsupported privileged action.",
            )
        ),
        llm_timeout_seconds=1,
    )

    state = asyncio.run(
        graph.ainvoke(
            {
                "request": request,
                "references": JavaKnowledgeRetrievalAdapter().adapt(request.retrieved_sources),
                "correlation_id": "test-correlation",
            },
            config={"recursion_limit": 8},
        )
    )

    assert state["response"].recommendation == "escalate"
    assert state["response"].decision_reason == "sensitive_request"
    assert state["response"].sources == []
    assert "draft" not in state
