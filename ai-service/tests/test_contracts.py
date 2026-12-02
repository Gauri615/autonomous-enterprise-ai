from uuid import uuid4

import pytest
from pydantic import ValidationError

from app.schemas import AnalysisRequest


def test_analysis_contract_rejects_client_authority_fields() -> None:
    with pytest.raises(ValidationError):
        AnalysisRequest.model_validate(
            {
                "requestId": str(uuid4()),
                "agentRunId": str(uuid4()),
                "analysisMode": "support_answer",
                "question": "How do I reset my password?",
                "organizationId": str(uuid4()),
                "membershipId": str(uuid4()),
                "permissions": ["knowledge:retrieve"],
            }
        )


def test_analysis_contract_accepts_backend_request_and_retrieval_result() -> None:
    request_id = uuid4()
    run_id = uuid4()
    chunk_id = uuid4()
    document_id = uuid4()

    request = AnalysisRequest.model_validate(
        {
            "requestId": str(request_id),
            "agentRunId": str(run_id),
            "analysisMode": "support_answer",
            "question": "How do I reset my password?",
            "retrievedSources": [
                {
                    "documentId": str(document_id),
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

    assert request.request_id == request_id
    assert request.agent_run_id == run_id
    assert request.retrieved_sources[0].chunk_id == chunk_id
