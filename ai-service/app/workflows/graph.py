import asyncio
import re
from typing import Literal

from langgraph.graph import END, START, StateGraph

from app.agents.prompts import build_messages
from app.llm.provider import LLMProvider, LLMProviderError
from app.retrieval.models import KnowledgeReference
from app.schemas import AnalysisResponse, KnowledgeCitation
from app.workflows.state import AnalysisState


_SENSITIVE_REQUEST = re.compile(
    r"\b("
    r"grant (?:me )?(?:admin|administrator|privileged|production) access|"
    r"elevate (?:my )?privileges|"
    r"bypass (?:security|multi.factor|mfa|authentication|access controls?)|"
    r"disable (?:security|mfa|multi.factor|endpoint protection|audit logging)|"
    r"(?:reveal|share|send|expose) (?:the )?(?:password|credential|secret|api key|token)|"
    r"reset (?:someone else'?s|another user'?s) password|"
    r"delete (?:production )?(?:data|database|account)"
    r")\b",
    re.IGNORECASE,
)


def build_analysis_graph(
    provider: LLMProvider, llm_timeout_seconds: float
):
    def classify(state: AnalysisState) -> dict[str, object]:
        request = state["request"]
        if _SENSITIVE_REQUEST.search(request.question):
            return {
                "decision_reason": "sensitive_request",
                "response": AnalysisResponse(
                    request_id=request.request_id,
                    agent_run_id=request.agent_run_id,
                    recommendation="escalate",
                    decision_reason="sensitive_request",
                    answer="This request needs review by an authorized support professional.",
                    suggestions=[],
                    sources=[],
                ),
            }
        if not state["references"]:
            return {
                "decision_reason": "insufficient_evidence",
                "response": AnalysisResponse(
                    request_id=request.request_id,
                    agent_run_id=request.agent_run_id,
                    recommendation="escalate",
                    decision_reason="insufficient_evidence",
                    answer="I could not find authorized knowledge to support a reliable answer. A support professional should review this request.",
                    suggestions=[],
                    sources=[],
                ),
            }
        return {}

    def continue_after_classification(state: AnalysisState) -> Literal["prepare", "stop"]:
        return "stop" if "response" in state else "prepare"

    async def prepare(state: AnalysisState) -> dict[str, object]:
        request = state["request"]
        references: list[KnowledgeReference] = state["references"]
        return {
            "messages": build_messages(
                request.question,
                request.include_troubleshooting,
                references,
            )
        }

    async def generate(state: AnalysisState) -> dict[str, object]:
        try:
            async with asyncio.timeout(llm_timeout_seconds):
                draft = await provider.generate(state["messages"])
        except TimeoutError:
            return {"failure": "provider_timeout"}
        except LLMProviderError as exception:
            return {"failure": exception.failure_code}
        return {"draft": draft}

    def continue_after_generation(
        state: AnalysisState,
    ) -> Literal["validate", "stop"]:
        if "failure" in state or "draft" not in state:
            return "stop"
        return "validate"

    def validate(state: AnalysisState) -> dict[str, object]:
        draft = state["draft"]
        references = {reference.chunk_id: reference for reference in state["references"]}
        if any(chunk_id not in references for chunk_id in draft.cited_chunk_ids):
            return {"failure": "invalid_model_output"}

        cited_ids = dict.fromkeys(draft.cited_chunk_ids)
        citations = [
            KnowledgeCitation(
                document_id=references[chunk_id].document_id,
                chunk_id=references[chunk_id].chunk_id,
                document_key=references[chunk_id].document_key,
                revision=references[chunk_id].revision,
                title=references[chunk_id].title,
                source_reference=references[chunk_id].source_reference,
                chunk_number=references[chunk_id].chunk_number,
            )
            for chunk_id in cited_ids
        ]
        request = state["request"]
        decision_reason = draft.decision_reason
        recommendation = draft.recommendation
        answer = draft.answer
        suggestions = draft.suggestions
        if decision_reason in {"sensitive_request", "conflicting_evidence", "uncertain"}:
            recommendation = "escalate"
            answer = (
                "The available information is not sufficient for a safe, reliable answer. "
                "A support professional should review this request."
            )
            suggestions = []
            citations = []
        elif recommendation == "answer" and not citations:
            recommendation = "escalate"
            decision_reason = "insufficient_evidence"
            answer = (
                "I could not verify an answer from the authorized knowledge sources. "
                "A support professional should review this request."
            )
            suggestions = []
        elif recommendation == "answer":
            decision_reason = "supported_information"
        elif recommendation == "clarify":
            decision_reason = "clarification_required"
        else:
            decision_reason = (
                decision_reason
                if decision_reason in {"conflicting_evidence", "uncertain"}
                else "human_review_required"
            )
            answer = (
                "This request needs review by a support professional before a reliable answer "
                "can be provided."
            )
            suggestions = []
            citations = []
        return {
            "response": AnalysisResponse(
                request_id=request.request_id,
                agent_run_id=request.agent_run_id,
                recommendation=recommendation,
                decision_reason=decision_reason,
                answer=answer,
                suggestions=suggestions,
                sources=citations,
            )
        }

    graph = StateGraph(AnalysisState)
    graph.add_node("classify", classify)
    graph.add_node("prepare", prepare)
    graph.add_node("generate", generate)
    graph.add_node("validate", validate)
    graph.add_edge(START, "classify")
    graph.add_conditional_edges(
        "classify",
        continue_after_classification,
        {"prepare": "prepare", "stop": END},
    )
    graph.add_edge("prepare", "generate")
    graph.add_conditional_edges(
        "generate",
        continue_after_generation,
        {"validate": "validate", "stop": END},
    )
    graph.add_edge("validate", END)
    return graph.compile()
