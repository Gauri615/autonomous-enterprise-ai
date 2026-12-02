export interface ApiEnvelope<T> {
  data: T;
  meta: {
    correlationId: string | null;
    page?: {
      limit: number;
      nextCursor: string | null;
    } | null;
  };
}

export interface ApiFieldError {
  field: string;
  message: string;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  errorCode: string;
  message: string;
  path: string;
  correlationId: string | null;
  fieldErrors: ApiFieldError[];
}

export interface CsrfTokenResponse {
  headerName: string;
  parameterName: string;
  token: string;
}

export interface AuthenticatedSession {
  identityPrincipalId: string;
}

export interface OrganizationMembershipOption {
  membershipId: string;
  organizationId: string;
  organizationName: string;
}

export interface OrganizationContext {
  organizationId: string;
  membershipId: string;
  organizationName: string;
}

export interface EffectivePermissions {
  organizationId: string;
  membershipId: string;
  permissions: string[];
}

export interface OrganizationMembershipDirectoryEntry {
  membershipId: string;
  status: "ACTIVE";
  activatedAt: string | null;
}

export type SupportRequestStatus =
  | "open"
  | "in_progress"
  | "answered"
  | "escalated"
  | "awaiting_approval"
  | "rejected"
  | "failed"
  | "closed";

export interface SupportRequestSummary {
  requestId: string;
  requesterMembershipId: string;
  assignedToMembershipId: string | null;
  title: string;
  status: SupportRequestStatus;
  createdAt: string;
  updatedAt: string;
}

export interface SupportRequestDetail extends SupportRequestSummary {
  description: string;
  resolvedAt: string | null;
  rowVersion: number;
}

export interface RequestMessage {
  messageId: string;
  requestId: string;
  authorMembershipId: string | null;
  authorKind: "membership" | "system" | "ai";
  messageKind: "clarification" | "response" | "internal_note";
  body: string;
  createdAt: string;
}

export type AnalysisRecommendation = "answer" | "clarify" | "escalate";
export type AnalysisDecisionReason =
  | "supported_information"
  | "insufficient_evidence"
  | "sensitive_request"
  | "conflicting_evidence"
  | "uncertain"
  | "clarification_required"
  | "human_review_required";

export interface AnalysisCitation {
  documentId: string;
  chunkId: string;
  documentKey: string;
  revision: number;
  title: string;
  sourceReference: string | null;
  chunkNumber: number;
}

export interface AnalysisResult {
  requestId: string;
  agentRunId: string;
  recommendation: AnalysisRecommendation;
  decisionReason: AnalysisDecisionReason;
  answer: string;
  suggestions: string[];
  sources: AnalysisCitation[];
}

export interface AgentRunOutcome {
  requestId: string;
  agentRunId: string;
  status: string;
  configVersion: number;
  result: AnalysisResult;
  resultMessageId: string | null;
  startedAt: string;
  completedAt: string | null;
}

export interface AgentRunStatus {
  requestId: string;
  agentRunId: string;
  status: string;
  configVersion: number;
  attemptCount: number;
  startedAt: string;
  completedAt: string | null;
}

export type KnowledgeAccessMode = "ORGANIZATION_WIDE" | "RESTRICTED";
export type KnowledgeDocumentStatus = "draft" | "active" | "archived";

export interface KnowledgeDocument {
  documentId: string;
  documentKey: string;
  revision: number;
  title: string;
  sourceReference: string | null;
  accessMode: KnowledgeAccessMode;
  status: KnowledgeDocumentStatus;
  curatedByMembershipId: string | null;
  createdAt: string;
  updatedAt: string;
  rowVersion: number;
}

export interface KnowledgeChunk {
  chunkId: string;
  chunkNumber: number;
  content: string;
}

export interface KnowledgeGrant {
  grantId: string;
  targetId: string;
  status: "ACTIVE" | "REVOKED";
  grantedAt: string;
  grantedByMembershipId: string;
  revokedAt: string | null;
  revokedByMembershipId: string | null;
}

export interface KnowledgeGrantSummary {
  grantType: "user" | "role";
  grantId: string;
  targetId: string;
  targetStatus: string;
  status: "ACTIVE" | "REVOKED";
  grantedAt: string;
  grantedByMembershipId: string;
  revokedAt: string | null;
  revokedByMembershipId: string | null;
}

export interface KnowledgeRetrievalResult {
  documentId: string;
  chunkId: string;
  documentKey: string;
  revision: number;
  title: string;
  sourceReference: string | null;
  chunkNumber: number;
  content: string;
}

export type ApprovalStatus = "pending" | "approved" | "rejected" | "expired";

export interface Approval {
  approvalId: string;
  requestId: string;
  agentRunId: string | null;
  agentDefinitionId: string | null;
  configVersion: number | null;
  toolKey: string;
  toolVersion: string;
  policyVersion: number;
  status: ApprovalStatus;
  proposedAction: {
    category: "network" | "account" | "device" | "access";
    symptom: string;
  };
  requestedByMembershipId: string;
  decidedByMembershipId: string | null;
  requestedAt: string;
  decidedAt: string | null;
  expiresAt: string;
}

export interface ToolSummary {
  toolKey: string;
  version: string;
  description: string;
  approvalRequired: boolean;
  simulationLabel: string;
}

export interface ToolExecution {
  executionId: string;
  approvalId: string;
  requestId: string;
  status: "pending" | "running" | "completed" | "failed";
  result: {
    simulationOnly: true;
    toolKey: string;
    category: string;
    summary: string;
    effect: string;
  } | null;
  startedAt: string;
  completedAt: string | null;
}

export interface ToolExecutionRecord {
  execution: ToolExecution;
  loadedAt: string;
}

export interface ToolExecutionHistoryItem {
  execution: ToolExecution;
  agentRunId: string | null;
  agentDefinitionId: string | null;
  configVersion: number | null;
  toolKey: string;
  toolVersion: string;
  policyVersion: number;
  executedByMembershipId: string;
  correlationId: string;
}
