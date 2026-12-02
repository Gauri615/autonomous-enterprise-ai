import json
from collections.abc import Sequence

from openai import APITimeoutError, AsyncOpenAI, OpenAIError
from pydantic import ValidationError

from app.llm.contracts import LLMAnalysisDraft, LLMMessage
from app.llm.provider import LLMProviderError


class OpenAILLMProvider:
    def __init__(
        self,
        api_key: str,
        model: str,
        timeout_seconds: float,
        max_retries: int,
    ) -> None:
        self._model = model
        self._client = AsyncOpenAI(
            api_key=api_key,
            base_url="https://api.openai.com/v1",
            timeout=timeout_seconds,
            max_retries=max_retries,
        )

    @property
    def is_ready(self) -> bool:
        return bool(self._model)

    async def generate(self, messages: Sequence[LLMMessage]) -> LLMAnalysisDraft:
        try:
            response = await self._client.chat.completions.create(
                model=self._model,
                messages=[message.model_dump() for message in messages],
                response_format={"type": "json_object"},
                max_completion_tokens=2000,
            )
        except APITimeoutError:
            raise LLMProviderError("provider_timeout") from None
        except OpenAIError:
            raise LLMProviderError("provider_unavailable") from None

        content = response.choices[0].message.content if response.choices else None
        if content is None:
            raise LLMProviderError("invalid_model_output")

        try:
            payload = json.loads(content)
            return LLMAnalysisDraft.model_validate(payload)
        except (json.JSONDecodeError, ValidationError, TypeError):
            raise LLMProviderError("invalid_model_output") from None
