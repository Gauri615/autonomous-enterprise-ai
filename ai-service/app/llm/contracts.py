from typing import Literal
from uuid import UUID

from pydantic import Field

from app.schemas import WireModel


class LLMMessage(WireModel):
    role: Literal["system", "user"]
    content: str


class LLMAnalysisDraft(WireModel):
    recommendation: Literal["answer", "clarify", "escalate"]
    decision_reason: Literal[
        "supported_information",
        "insufficient_evidence",
        "sensitive_request",
        "conflicting_evidence",
        "uncertain",
        "clarification_required",
        "human_review_required",
    ] = "uncertain"
    answer: str = Field(min_length=1, max_length=8_000)
    suggestions: list[str] = Field(default_factory=list, max_length=5)
    cited_chunk_ids: list[UUID] = Field(default_factory=list, max_length=20)
