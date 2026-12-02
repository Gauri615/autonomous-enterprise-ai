import asyncio
from types import SimpleNamespace
from unittest.mock import AsyncMock
from uuid import uuid4

import pytest

from app.config import Settings
from app.llm.contracts import LLMMessage
from app.llm.disabled import DisabledLLMProvider
from app.llm.factory import create_llm_provider
from app.llm.openai_provider import OpenAILLMProvider
from app.llm.provider import LLMProviderError


def _provider(content: str) -> OpenAILLMProvider:
    provider = OpenAILLMProvider(
        api_key="test-key",
        model="test-model",
        timeout_seconds=1,
        max_retries=0,
    )
    provider._client.chat.completions.create = AsyncMock(
        return_value=SimpleNamespace(
            choices=[SimpleNamespace(message=SimpleNamespace(content=content))]
        )
    )
    return provider


def test_openai_provider_validates_structured_draft() -> None:
    chunk_id = uuid4()
    provider = _provider(
        '{"recommendation":"answer","answer":"Use the reset portal.",'
        f'"suggestions":[],"citedChunkIds":["{chunk_id}"]' + "}"
    )

    draft = asyncio.run(
        provider.generate([LLMMessage(role="user", content="question")])
    )

    assert draft.cited_chunk_ids == [chunk_id]


def test_openai_provider_rejects_malformed_structured_output() -> None:
    provider = _provider("not-json")

    with pytest.raises(LLMProviderError, match="invalid_model_output"):
        asyncio.run(provider.generate([LLMMessage(role="user", content="question")]))


def test_openai_provider_stays_disabled_without_credentials() -> None:
    provider = create_llm_provider(
        Settings(llm_provider="openai", llm_model="test-model", llm_api_key=None)
    )

    assert isinstance(provider, DisabledLLMProvider)
    assert not provider.is_ready
