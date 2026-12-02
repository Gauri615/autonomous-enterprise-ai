from collections.abc import Sequence

from app.llm.contracts import LLMAnalysisDraft, LLMMessage
from app.llm.provider import LLMProviderError


class DisabledLLMProvider:
    @property
    def is_ready(self) -> bool:
        return False

    async def generate(self, messages: Sequence[LLMMessage]) -> LLMAnalysisDraft:
        raise LLMProviderError("provider_unavailable")
