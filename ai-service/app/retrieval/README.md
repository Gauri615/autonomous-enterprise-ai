# Retrieval

`JavaKnowledgeRetrievalAdapter` maps the existing Spring Boot retrieval-result schema into graph context and rejects duplicate chunk IDs. Spring Boot must perform retrieval first under the authenticated membership and send only permission-eligible results. The AI service does not query Java or MariaDB. The Java endpoint's current session-bound authorization and lack of a machine-authenticated route make direct AI-service HTTP retrieval inappropriate until a separate backend contract is implemented.
