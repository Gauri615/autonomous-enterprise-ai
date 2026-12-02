# Workflows

The analysis graph is request-scoped and finite: classify sensitive requests and empty evidence, prepare a prompt, invoke the configured provider, validate the recommendation and cited chunk IDs, then return. There are no loops, tools, checkpoint persistence, or authoritative business-state transitions. Spring Boot owns durable runs, citation revalidation, support-request status, and response-message persistence. Sensitive-pattern detection is a narrow deterministic gate, not comprehensive classification; model-reported uncertainty/conflict is probabilistic.
