from app.config import Settings
from app.llm.disabled import DisabledLLMProvider
from app.llm.openai_provider import OpenAILLMProvider
from app.llm.provider import LLMProvider


def create_llm_provider(settings: Settings) -> LLMProvider:
    if settings.llm_provider == "disabled":
        return DisabledLLMProvider()
    if settings.llm_provider == "openai":
        api_key = (
            settings.llm_api_key.get_secret_value()
            if settings.llm_api_key is not None
            else ""
        )
        if not api_key or not settings.llm_model:
            return DisabledLLMProvider()
        return OpenAILLMProvider(
            api_key=api_key,
            model=settings.llm_model,
            timeout_seconds=settings.llm_timeout_seconds,
            max_retries=settings.llm_max_retries,
        )
    raise RuntimeError("The configured LLM provider is not supported.")
