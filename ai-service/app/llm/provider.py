from collections.abc import Sequence
from typing import Protocol

from app.llm.contracts import LLMAnalysisDraft, LLMMessage


class LLMProviderError(Exception):
    def __init__(self, failure_code: str) -> None:
        super().__init__(failure_code)
        self.failure_code = failure_code


class LLMProvider(Protocol):
    @property
    def is_ready(self) -> bool: ...

    async def generate(self, messages: Sequence[LLMMessage]) -> LLMAnalysisDraft: ...
