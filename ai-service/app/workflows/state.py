from typing import Literal, TypedDict

from app.llm.contracts import LLMAnalysisDraft, LLMMessage
from app.retrieval.models import KnowledgeReference
from app.schemas import AnalysisRequest, AnalysisResponse


WorkflowFailure = Literal[
    "provider_unavailable",
    "provider_timeout",
    "invalid_model_output",
]


class AnalysisState(TypedDict, total=False):
    request: AnalysisRequest
    correlation_id: str | None
    references: list[KnowledgeReference]
    decision_reason: str
    messages: list[LLMMessage]
    draft: LLMAnalysisDraft
    response: AnalysisResponse
    failure: WorkflowFailure
