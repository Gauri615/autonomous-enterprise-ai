from collections.abc import Sequence

from app.errors import ServiceError
from app.retrieval.models import KnowledgeReference
from app.schemas import JavaKnowledgeRetrievalResult


class JavaKnowledgeRetrievalAdapter:
    def adapt(
        self, results: Sequence[JavaKnowledgeRetrievalResult]
    ) -> list[KnowledgeReference]:
        chunk_ids = [result.chunk_id for result in results]
        if len(chunk_ids) != len(set(chunk_ids)):
            raise ServiceError(
                400,
                "INVALID_RETRIEVAL_CONTEXT",
                "The supplied knowledge context is invalid.",
            )
        return [
            KnowledgeReference(
                document_id=result.document_id,
                chunk_id=result.chunk_id,
                document_key=result.document_key,
                revision=result.revision,
                title=result.title,
                source_reference=result.source_reference,
                chunk_number=result.chunk_number,
                content=result.content,
            )
            for result in results
        ]
