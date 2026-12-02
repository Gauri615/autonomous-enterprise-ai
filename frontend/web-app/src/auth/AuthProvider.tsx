import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { ApiError } from "../api/client";
import { authApi, permissionApi } from "../api/endpoints";
import type {
  AuthenticatedSession,
  OrganizationContext,
  OrganizationMembershipOption,
} from "../types";

type AuthStatus = "loading" | "unauthenticated" | "authenticated" | "error";

interface AuthState {
  status: AuthStatus;
  session: AuthenticatedSession | null;
  memberships: OrganizationMembershipOption[];
  organizationContext: OrganizationContext | null;
  permissions: string[];
  error: ApiError | null;
}

interface AuthContextValue extends AuthState {
  refresh: (silent?: boolean) => Promise<void>;
  selectOrganization: (membershipId: string) => Promise<void>;
  clearOrganization: () => Promise<void>;
  logout: () => Promise<void>;
  hasPermission: (permission: string) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function noSelectedContext(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    (error.status === 403 || error.status === 404 || error.status === 409)
  );
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>({
    status: "loading",
    session: null,
    memberships: [],
    organizationContext: null,
    permissions: [],
    error: null,
  });

  const refresh = useCallback(async (silent = false) => {
    if (!silent) {
      setState((current) => ({ ...current, status: "loading", error: null }));
    }
    try {
      const session = await authApi.getSession();
      const memberships = await authApi.listMemberships();
      let organizationContext: OrganizationContext | null = null;
      try {
        organizationContext = await authApi.getOrganizationContext();
      } catch (error) {
        if (!noSelectedContext(error)) throw error;
      }
      const permissions = organizationContext
        ? (await permissionApi.getEffective()).data.permissions
        : [];
      setState({
        status: "authenticated",
        session,
        memberships,
        organizationContext,
        permissions,
        error: null,
      });
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        setState({
          status: "unauthenticated",
          session: null,
          memberships: [],
          organizationContext: null,
          permissions: [],
          error: null,
        });
        return;
      }
      const apiError =
        error instanceof ApiError
          ? error
          : new ApiError(0, "SESSION_LOAD_FAILED", "The session could not be loaded.");
      setState((current) => ({ ...current, status: "error", error: apiError }));
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  useEffect(() => {
    const expireSession = () => {
      setState({
        status: "unauthenticated",
        session: null,
        memberships: [],
        organizationContext: null,
        permissions: [],
        error: null,
      });
    };
    window.addEventListener("enterprise:session-expired", expireSession);
    return () => window.removeEventListener("enterprise:session-expired", expireSession);
  }, []);

  const selectOrganization = useCallback(async (membershipId: string) => {
    const organizationContext = await authApi.selectOrganizationContext(membershipId);
    setState((current) => ({
      ...current,
      status: "authenticated",
      organizationContext,
      permissions: [],
      error: null,
    }));
    const permissions = (await permissionApi.getEffective()).data.permissions;
    setState((current) => ({ ...current, permissions }));
  }, []);

  const clearOrganization = useCallback(async () => {
    await authApi.clearOrganizationContext();
    setState((current) => ({
      ...current,
      organizationContext: null,
      permissions: [],
      error: null,
    }));
  }, []);

  const logout = useCallback(async () => {
    await authApi.logout();
    setState({
      status: "unauthenticated",
      session: null,
      memberships: [],
      organizationContext: null,
      permissions: [],
      error: null,
    });
  }, []);

  const value = useMemo(
    () => ({
      ...state,
      refresh,
      selectOrganization,
      clearOrganization,
      logout,
      hasPermission: (permission: string) => state.permissions.includes(permission),
    }),
    [state, refresh, selectOrganization, clearOrganization, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used within AuthProvider.");
  return value;
}
