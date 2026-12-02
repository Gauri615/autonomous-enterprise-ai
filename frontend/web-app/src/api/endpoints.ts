import { apiRequest } from "./client";
import type {
  AgentRunOutcome,
  AgentRunStatus,
  ApiEnvelope,
  Approval,
  AuthenticatedSession,
  EffectivePermissions,
  KnowledgeChunk,
  KnowledgeDocument,
  KnowledgeGrant,
  KnowledgeGrantSummary,
  KnowledgeRetrievalResult,
  OrganizationContext,
  OrganizationMembershipOption,
  OrganizationMembershipDirectoryEntry,
  RequestMessage,
  SupportRequestDetail,
  SupportRequestStatus,
  SupportRequestSummary,
  ToolExecution,
  ToolExecutionHistoryItem,
  ToolSummary,
} from "../types";

const supportPath = "/api/v1/support-requests";
const knowledgePath = "/api/v1/knowledge";

export const authApi = {
  getSession: () => apiRequest<AuthenticatedSession>("GET", "/api/v1/auth/session"),
  listMemberships: () =>
    apiRequest<OrganizationMembershipOption[]>("GET", "/api/v1/auth/organization-context/options"),
  getOrganizationContext: () =>
    apiRequest<OrganizationContext>("GET", "/api/v1/auth/organization-context"),
  selectOrganizationContext: (membershipId: string) =>
    apiRequest<OrganizationContext>("PUT", "/api/v1/auth/organization-context", {
      body: { membershipId },
    }),
  clearOrganizationContext: () =>
    apiRequest<void>("DELETE", "/api/v1/auth/organization-context"),
  logout: () => apiRequest<void>("POST", "/api/v1/auth/logout"),
};

export const permissionApi = {
  getEffective: () =>
    apiRequest<ApiEnvelope<EffectivePermissions>>("GET", "/api/v1/permissions"),
};

export const organizationApi = {
  listMembers: (options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<OrganizationMembershipDirectoryEntry[]>>(
      "GET",
      "/api/v1/organization-memberships",
      { params: options },
    ),
};

export const supportApi = {
  list: (options: { limit: number; cursor?: string; status?: SupportRequestStatus | "" }) =>
    apiRequest<ApiEnvelope<SupportRequestSummary[]>>("GET", supportPath, {
      params: {
        limit: options.limit,
        cursor: options.cursor,
        status: options.status || undefined,
      },
    }),
  create: (body: { title: string; description: string }, idempotencyKey: string) =>
    apiRequest<ApiEnvelope<SupportRequestDetail>>("POST", supportPath, {
      body,
      headers: { "Idempotency-Key": idempotencyKey },
    }),
  get: (requestId: string) =>
    apiRequest<ApiEnvelope<SupportRequestDetail>>("GET", `${supportPath}/${requestId}`),
  updateStatus: (
    requestId: string,
    body: { outcomeStatus: "in_progress" | "answered" | "escalated"; reason?: string },
  ) =>
    apiRequest<ApiEnvelope<SupportRequestDetail>>("PATCH", `${supportPath}/${requestId}`, { body }),
  assign: (requestId: string, assignedToMembershipId: string | null) =>
    apiRequest<ApiEnvelope<SupportRequestDetail>>("PATCH", `${supportPath}/${requestId}/assignment`, {
      body: { assignedToMembershipId },
    }),
  close: (requestId: string) =>
    apiRequest<ApiEnvelope<SupportRequestDetail>>("POST", `${supportPath}/${requestId}/close`),
  listMessages: (requestId: string, options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<RequestMessage[]>>(
      "GET",
      `${supportPath}/${requestId}/messages`,
      { params: options },
    ),
  createMessage: (
    requestId: string,
    body: { messageKind: "clarification" | "response" | "internal_note"; body: string },
    idempotencyKey: string,
  ) =>
    apiRequest<ApiEnvelope<RequestMessage>>("POST", `${supportPath}/${requestId}/messages`, {
      body,
      headers: { "Idempotency-Key": idempotencyKey },
    }),
  analyze: (
    requestId: string,
    body: { includeTroubleshooting: boolean },
    idempotencyKey: string,
  ) =>
    apiRequest<ApiEnvelope<AgentRunOutcome>>("POST", `${supportPath}/${requestId}/analysis`, {
      body,
      headers: { "Idempotency-Key": idempotencyKey },
    }),
  getAgentRun: (requestId: string, agentRunId: string) =>
    apiRequest<ApiEnvelope<AgentRunStatus>>(
      "GET",
      `${supportPath}/${requestId}/agent-runs/${agentRunId}`,
    ),
  listAnalysisResults: (requestId: string, options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<AgentRunOutcome[]>>(
      "GET",
      `${supportPath}/${requestId}/analysis-results`,
      { params: options },
    ),
};

export const knowledgeApi = {
  list: (options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<KnowledgeDocument[]>>("GET", `${knowledgePath}/documents`, {
      params: options,
    }),
  get: (documentId: string) =>
    apiRequest<ApiEnvelope<KnowledgeDocument>>("GET", `${knowledgePath}/documents/${documentId}`),
  getStatus: (documentId: string) =>
    apiRequest<ApiEnvelope<KnowledgeDocument>>(
      "GET",
      `${knowledgePath}/documents/${documentId}/status`,
    ),
  create: (body: {
    documentKey: string;
    revision: number;
    title: string;
    sourceReference: string | null;
    accessMode: "ORGANIZATION_WIDE" | "RESTRICTED";
  }) => apiRequest<ApiEnvelope<KnowledgeDocument>>("POST", `${knowledgePath}/documents`, { body }),
  update: (
    documentId: string,
    body: {
      title: string;
      sourceReference: string | null;
      accessMode: "ORGANIZATION_WIDE" | "RESTRICTED";
    },
  ) =>
    apiRequest<ApiEnvelope<KnowledgeDocument>>(
      "PUT",
      `${knowledgePath}/documents/${documentId}`,
      { body },
    ),
  ingest: (documentId: string, content: string) =>
    apiRequest<ApiEnvelope<KnowledgeDocument>>(
      "POST",
      `${knowledgePath}/documents/${documentId}/ingestion`,
      { body: { content } },
    ),
  chunks: (documentId: string) =>
    apiRequest<ApiEnvelope<KnowledgeChunk[]>>(
      "GET",
      `${knowledgePath}/documents/${documentId}/chunks`,
    ),
  archive: (documentId: string) =>
    apiRequest<ApiEnvelope<KnowledgeDocument>>(
      "POST",
      `${knowledgePath}/documents/${documentId}/archive`,
    ),
  grantUser: (documentId: string, targetId: string) =>
    apiRequest<ApiEnvelope<KnowledgeGrant>>(
      "POST",
      `${knowledgePath}/documents/${documentId}/user-grants`,
      { body: { targetId } },
    ),
  revokeUserGrant: (documentId: string, grantId: string) =>
    apiRequest<ApiEnvelope<KnowledgeGrant>>(
      "DELETE",
      `${knowledgePath}/documents/${documentId}/user-grants/${grantId}`,
    ),
  listUserGrants: (documentId: string, options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<KnowledgeGrantSummary[]>>(
      "GET",
      `${knowledgePath}/documents/${documentId}/user-grants`,
      { params: options },
    ),
  grantRole: (documentId: string, targetId: string) =>
    apiRequest<ApiEnvelope<KnowledgeGrant>>(
      "POST",
      `${knowledgePath}/documents/${documentId}/role-grants`,
      { body: { targetId } },
    ),
  revokeRoleGrant: (documentId: string, grantId: string) =>
    apiRequest<ApiEnvelope<KnowledgeGrant>>(
      "DELETE",
      `${knowledgePath}/documents/${documentId}/role-grants/${grantId}`,
    ),
  listRoleGrants: (documentId: string, options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<KnowledgeGrantSummary[]>>(
      "GET",
      `${knowledgePath}/documents/${documentId}/role-grants`,
      { params: options },
    ),
  retrieve: (query: string, limit: number) =>
    apiRequest<ApiEnvelope<KnowledgeRetrievalResult[]>>("POST", `${knowledgePath}/retrieval`, {
      body: { query, limit },
    }),
};

export const approvalApi = {
  list: (status: "PENDING" | "APPROVED" | "REJECTED" | "EXPIRED" = "PENDING", limit = 50) =>
    apiRequest<ApiEnvelope<Approval[]>>("GET", "/api/v1/approvals", {
      params: { status, limit },
    }),
  get: (approvalId: string) =>
    apiRequest<ApiEnvelope<Approval>>("GET", `/api/v1/approvals/${approvalId}`),
  create: (
    requestId: string,
    body: {
      toolKey: string;
      toolVersion: string;
      arguments: { category: "network" | "account" | "device" | "access"; symptom: string };
      agentRunId?: string;
    },
    idempotencyKey: string,
  ) =>
    apiRequest<ApiEnvelope<Approval>>(
      "POST",
      `/api/v1/support-requests/${requestId}/approvals`,
      { body, headers: { "Idempotency-Key": idempotencyKey } },
    ),
  approve: (approvalId: string) =>
    apiRequest<ApiEnvelope<Approval>>("POST", `/api/v1/approvals/${approvalId}/approve`, {
      body: { decision: "approve" },
    }),
  reject: (approvalId: string) =>
    apiRequest<ApiEnvelope<Approval>>("POST", `/api/v1/approvals/${approvalId}/reject`, {
      body: { decision: "reject" },
    }),
};

export const toolApi = {
  list: () => apiRequest<ApiEnvelope<ToolSummary[]>>("GET", "/api/v1/tools"),
  listExecutions: (options: { limit: number; cursor?: string }) =>
    apiRequest<ApiEnvelope<ToolExecutionHistoryItem[]>>(
      "GET",
      "/api/v1/tool-executions",
      { params: options },
    ),
  execute: (approvalId: string, idempotencyKey: string) =>
    apiRequest<ApiEnvelope<ToolExecution>>("POST", "/api/v1/tool-executions", {
      body: { approvalId },
      headers: { "Idempotency-Key": idempotencyKey },
    }),
  getExecution: (executionId: string) =>
    apiRequest<ApiEnvelope<ToolExecution>>("GET", `/api/v1/tool-executions/${executionId}`),
};
