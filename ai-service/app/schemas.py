from datetime import datetime
from typing import Annotated, Generic, Literal, TypeVar
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator


def to_camel(value: str) -> str:
    first, *rest = value.split("_")
    return first + "".join(part.capitalize() for part in rest)


class WireModel(BaseModel):
    model_config = ConfigDict(
        alias_generator=to_camel,
        extra="forbid",
        populate_by_name=True,
    )


class JavaKnowledgeRetrievalResult(WireModel):
    document_id: UUID
    chunk_id: UUID
    document_key: str = Field(min_length=1, max_length=100)
    revision: int = Field(ge=1)
    title: str = Field(min_length=1, max_length=255)
    source_reference: str | None = Field(default=None, max_length=1_000)
    chunk_number: int = Field(ge=1)
    content: str = Field(min_length=1, max_length=2_000)


class AnalysisRequest(WireModel):
    request_id: UUID
    agent_run_id: UUID
    analysis_mode: Literal["support_answer"]
    question: str = Field(min_length=1, max_length=12_000)
    include_troubleshooting: bool = False
    retrieved_sources: list[JavaKnowledgeRetrievalResult] = Field(
        default_factory=list, max_length=20
    )

    @field_validator("question")
    @classmethod
    def question_must_not_be_blank(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("Question must not be blank.")
        return value


class KnowledgeCitation(WireModel):
    document_id: UUID
    chunk_id: UUID
    document_key: str
    revision: int
    title: str
    source_reference: str | None = None
    chunk_number: int


class AnalysisResponse(WireModel):
    request_id: UUID
    agent_run_id: UUID
    recommendation: Literal["answer", "clarify", "escalate"]
    decision_reason: Literal[
        "supported_information",
        "insufficient_evidence",
        "sensitive_request",
        "conflicting_evidence",
        "uncertain",
        "clarification_required",
        "human_review_required",
    ]
    answer: str = Field(min_length=1, max_length=8_000)
    suggestions: list[Annotated[str, Field(min_length=1, max_length=2_000)]] = Field(
        default_factory=list, max_length=5
    )
    sources: list[KnowledgeCitation] = Field(default_factory=list, max_length=20)

    @field_validator("answer")
    @classmethod
    def answer_must_not_be_blank(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("Answer must not be blank.")
        return value

    @field_validator("suggestions")
    @classmethod
    def suggestions_must_not_be_blank(cls, value: list[str]) -> list[str]:
        if any(not suggestion.strip() for suggestion in value):
            raise ValueError("Suggestions must not be blank.")
        return value


ResultT = TypeVar("ResultT")


class ApiMeta(WireModel):
    correlation_id: str | None


class ApiResponse(BaseModel, Generic[ResultT]):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    data: ResultT
    meta: ApiMeta


class ApiFieldError(WireModel):
    field: str
    message: str


class ApiErrorResponse(WireModel):
    timestamp: datetime
    status: int
    error_code: str
    message: str
    path: str
    correlation_id: str | None
    field_errors: list[ApiFieldError] = Field(default_factory=list)


class ReadinessResponse(WireModel):
    status: Literal["ready", "not_ready"]
    checks: dict[str, bool]
