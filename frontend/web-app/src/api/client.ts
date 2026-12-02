import axios, { type AxiosRequestConfig, type Method } from "axios";
import type { ApiErrorResponse, CsrfTokenResponse } from "../types";

const apiBaseUrl = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, "");

const http = axios.create({
  baseURL: apiBaseUrl || undefined,
  withCredentials: true,
  headers: { Accept: "application/json" },
});

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: ApiErrorResponse["fieldErrors"];
  readonly correlationId: string | null;

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: ApiErrorResponse["fieldErrors"] = [],
    correlationId: string | null = null,
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.correlationId = correlationId;
  }
}

function isApiErrorResponse(value: unknown): value is ApiErrorResponse {
  if (typeof value !== "object" || value === null) return false;
  const candidate = value as Partial<ApiErrorResponse>;
  return (
    typeof candidate.errorCode === "string" &&
    typeof candidate.message === "string" &&
    typeof candidate.status === "number"
  );
}

function toApiError(error: unknown): ApiError {
  if (axios.isAxiosError<unknown>(error)) {
    const status = error.response?.status ?? 0;
    const payload = error.response?.data;
    if (status === 401) {
      window.dispatchEvent(new Event("enterprise:session-expired"));
    }
    if (isApiErrorResponse(payload)) {
      return new ApiError(
        status,
        payload.errorCode,
        payload.message,
        payload.fieldErrors ?? [],
        payload.correlationId,
      );
    }
    if (status === 401) {
      return new ApiError(status, "UNAUTHENTICATED", "Sign-in is required or your session has expired.");
    }
    if (status === 403) {
      return new ApiError(status, "FORBIDDEN", "You do not have permission to perform this operation.");
    }
    return new ApiError(status, "API_REQUEST_FAILED", "The request could not be completed.");
  }
  return new ApiError(0, "NETWORK_ERROR", "The service could not be reached. Check the connection and try again.");
}

export function apiUrl(path: string): string {
  return `${apiBaseUrl ?? ""}${path}`;
}

export async function apiRequest<T>(
  method: Method,
  path: string,
  options: {
    body?: unknown;
    headers?: Record<string, string>;
    params?: Record<string, string | number | undefined>;
  } = {},
): Promise<T> {
  try {
    const correlationId = crypto.randomUUID();
    const headers: Record<string, string> = {
      "X-Correlation-ID": correlationId,
      ...options.headers,
    };
    const normalizedMethod = method.toUpperCase();
    if (!["GET", "HEAD", "OPTIONS"].includes(normalizedMethod)) {
      const csrf = await http.get<CsrfTokenResponse>("/api/v1/auth/csrf", {
        headers: {
          Accept: "application/json",
          "X-Correlation-ID": correlationId,
        },
      });
      headers[csrf.data.headerName] = csrf.data.token;
    }

    const config: AxiosRequestConfig = {
      method,
      url: path,
      params: options.params,
      headers,
      data: options.body,
    };
    const response = await http.request<T>(config);
    return response.data;
  } catch (error) {
    throw toApiError(error);
  }
}

export function newIdempotencyKey(): string {
  return crypto.randomUUID();
}

export function idempotencyKeyFor<T>(
  previous: { fingerprint: string; key: string } | null,
  payload: T,
): { fingerprint: string; key: string } {
  const fingerprint = JSON.stringify(payload) ?? "undefined";
  if (previous?.fingerprint === fingerprint) return previous;
  return { fingerprint, key: newIdempotencyKey() };
}
