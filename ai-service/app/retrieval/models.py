from dataclasses import dataclass
from uuid import UUID


@dataclass(frozen=True)
class KnowledgeReference:
    document_id: UUID
    chunk_id: UUID
    document_key: str
    revision: int
    title: str
    source_reference: str | None
    chunk_number: int
    content: str
