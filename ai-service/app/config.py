from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import Field, SecretStr, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        populate_by_name=True,
    )

    service_host: str = Field(default="127.0.0.1", validation_alias="AI_SERVICE_HOST")
    service_port: int = Field(default=8090, ge=1, le=65535, validation_alias="AI_SERVICE_PORT")
    service_token: SecretStr | None = Field(default=None, validation_alias="AI_SERVICE_TOKEN")
    service_token_file: Path | None = Field(default=None, validation_alias="AI_SERVICE_TOKEN_FILE", exclude=True)
    tls_cert_file: Path | None = Field(default=None, validation_alias="AI_SERVICE_TLS_CERT_FILE")
    tls_key_file: Path | None = Field(default=None, validation_alias="AI_SERVICE_TLS_KEY_FILE")
    log_level: Literal["DEBUG", "INFO", "WARNING", "ERROR"] = Field(
        default="INFO", validation_alias="AI_LOG_LEVEL"
    )
    workflow_timeout_seconds: float = Field(
        default=8.0, gt=0, le=10, validation_alias="AI_WORKFLOW_TIMEOUT_SECONDS"
    )
    llm_timeout_seconds: float = Field(
        default=6.0, gt=0, le=8, validation_alias="AI_LLM_TIMEOUT_SECONDS"
    )
    graph_max_steps: int = Field(default=8, ge=3, le=16, validation_alias="AI_MAX_GRAPH_STEPS")
    max_request_bytes: int = Field(
        default=524_288, ge=1_024, le=2_097_152, validation_alias="AI_MAX_REQUEST_BYTES"
    )
    llm_provider: Literal["disabled", "openai"] = Field(
        default="disabled", validation_alias="LLM_PROVIDER"
    )
    llm_model: str | None = Field(default=None, validation_alias="LLM_MODEL")
    llm_api_key: SecretStr | None = Field(default=None, validation_alias="LLM_API_KEY")
    llm_api_key_file: Path | None = Field(default=None, validation_alias="LLM_API_KEY_FILE", exclude=True)
    llm_max_retries: int = Field(default=1, ge=0, le=2, validation_alias="LLM_MAX_RETRIES")

    @model_validator(mode="after")
    def validate_service_security(self) -> "Settings":
        if (self.tls_cert_file is None) != (self.tls_key_file is None):
            raise ValueError("AI_SERVICE_TLS_CERT_FILE and AI_SERVICE_TLS_KEY_FILE must be configured together.")
        if self.service_token is None and self.service_token_file is not None:
            try:
                token = self.service_token_file.read_text(encoding="utf-8").strip()
            except OSError as exc:
                raise ValueError("AI_SERVICE_TOKEN_FILE could not be read.") from exc
            self.service_token = SecretStr(token)
        if self.llm_api_key is None and self.llm_api_key_file is not None:
            try:
                api_key = self.llm_api_key_file.read_text(encoding="utf-8").strip()
            except OSError as exc:
                raise ValueError("LLM_API_KEY_FILE could not be read.") from exc
            self.llm_api_key = SecretStr(api_key)
        if self.service_token is not None and len(self.service_token.get_secret_value()) < 32:
            raise ValueError("AI_SERVICE_TOKEN must contain at least 32 characters.")
        return self


@lru_cache
def get_settings() -> Settings:
    return Settings()
