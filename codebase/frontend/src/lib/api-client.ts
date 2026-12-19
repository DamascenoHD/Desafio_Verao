import type {
  AdminCreateUserRequest,
  AdminSession,
  ApiErrorResponse,
  AuditLogItem,
  ContentItem,
  CreateContentRequest,
  DashboardData,
  ForceStopSessionRequest,
  GrantBlocksRequest,
  GrantBlocksResponse,
  LoginRequest,
  LoginResponse,
  MessageResponse,
  ReactivateUserRequest,
  ReactivateUserResponse,
  RegisterRequest,
  RegisterResponse,
  RemoveHoursRequest,
  RemoveHoursResponse,
  StartStudyRequest,
  StartStudyResponse,
  StopStudyResponse,
  UserSummary,
} from "@/types/api";

const AUTH_MODE = process.env.NEXT_PUBLIC_AUTH_MODE ?? "BEARER";
const COOKIE_AUTH_ENABLED = AUTH_MODE === "COOKIE_HTTPONLY";
const API_BASE_URL = (
  process.env.NEXT_PUBLIC_API_BASE_URL ??
  (COOKIE_AUTH_ENABLED ? "/api/bff" : "http://localhost:8080/api/v1")
).replace(/\/$/, "");

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly correlationId: string | null;
  readonly detalhes: ApiErrorResponse["detalhes"];

  constructor(message: string, status = 0, payload?: Partial<ApiErrorResponse>) {
    super(message);
    this.name = "ApiClientError";
    this.status = status;
    this.code = payload?.erro ?? "ERRO_REQUISICAO";
    this.correlationId = payload?.correlationId ?? null;
    this.detalhes = payload?.detalhes ?? [];
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try {
    const headers = new Headers(init.headers);
    headers.set("Content-Type", "application/json");
    headers.set("X-Requested-With", "CuiudoWeb");
    const storedToken = !COOKIE_AUTH_ENABLED && typeof window !== "undefined"
      ? window.localStorage.getItem("cuiudo_access_token")
      : null;
    if (!COOKIE_AUTH_ENABLED && storedToken && path !== "/auth/login") {
      headers.set("Authorization", `Bearer ${storedToken}`);
    }
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers,
      credentials: "include",
      cache: "no-store",
    });
  } catch {
    throw new ApiClientError(
      "Não foi possível conectar ao servidor. Verifique se o backend está em execução.",
    );
  }

  if (!response.ok) {
    if (response.status === 401 && path !== "/auth/login" && typeof window !== "undefined") {
      if (!COOKIE_AUTH_ENABLED) {
        window.localStorage.removeItem("cuiudo_access_token");
      }
      if (window.location.pathname !== "/login") {
        window.location.assign("/login");
      }
    }
    let payload: Partial<ApiErrorResponse> = {};
    try {
      payload = (await response.json()) as Partial<ApiErrorResponse>;
    } catch {
      // Algumas respostas intermediárias podem não conter JSON.
    }
    throw new ApiClientError(
      payload.mensagem ?? "Não foi possível concluir a solicitação.",
      response.status,
      payload,
    );
  }

  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

function toQuery<T extends object>(params: T): string {
  const query = new URLSearchParams();
  Object.entries(params as Record<string, string | number | undefined | null>).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      query.set(key, String(value));
    }
  });
  const value = query.toString();
  return value ? `?${value}` : "";
}

export const apiClient = {
  auth: {
    login: (body: LoginRequest) =>
      request<LoginResponse>("/auth/login", { method: "POST", body: JSON.stringify(body) }),
    register: (body: RegisterRequest) =>
      request<RegisterResponse>("/auth/register", { method: "POST", body: JSON.stringify(body) }),
    logout: () => request<MessageResponse>("/auth/logout", { method: "POST" }),
    me: () => request<UserSummary>("/auth/me"),
  },
  dashboard: {
    get: (ano?: number, mes?: number) =>
      request<DashboardData>(`/dashboard${toQuery({ ano, mes })}`),
  },
  contents: {
    list: () => request<ContentItem[]>("/contents"),
  },
  studies: {
    start: (body: StartStudyRequest) =>
      request<StartStudyResponse>("/studies/start", { method: "POST", body: JSON.stringify(body) }),
    stop: () => request<StopStudyResponse>("/studies/stop", { method: "POST" }),
    acknowledgeTimeout: (sessionId: number) =>
      request<MessageResponse>(`/studies/${sessionId}/ack-timeout`, { method: "POST" }),
  },
  admin: {
    listUsers: (params: { status?: string; busca?: string } = {}) =>
      request<UserSummary[]>(`/admin/users${toQuery(params)}`),
    createUser: (body: AdminCreateUserRequest) =>
      request<UserSummary>("/admin/users", { method: "POST", body: JSON.stringify(body) }),
    removeUser: (userId: number) =>
      request<MessageResponse>(`/admin/users/${userId}`, { method: "DELETE" }),
    reactivateUser: (userId: number, body: ReactivateUserRequest) =>
      request<ReactivateUserResponse>(`/admin/users/${userId}/reactivate`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    grantBlocks: (userId: number, body: GrantBlocksRequest) =>
      request<GrantBlocksResponse>(`/admin/users/${userId}/blocks`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    listContents: () => request<ContentItem[]>("/admin/contents"),
    createContent: (body: CreateContentRequest) =>
      request<ContentItem>("/admin/contents", { method: "POST", body: JSON.stringify(body) }),
    removeContent: (contentId: number) =>
      request<MessageResponse>(`/admin/contents/${contentId}`, { method: "DELETE" }),
    listSessions: (params: { userId?: number; page?: number; size?: number } = {}) =>
      request<AdminSession[]>(`/admin/sessions${toQuery(params)}`),
    forceStopSession: (sessionId: number, body: ForceStopSessionRequest) =>
      request<MessageResponse>(`/admin/sessions/${sessionId}/force-stop`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    removeHours: (sessionId: number, body: RemoveHoursRequest) =>
      request<RemoveHoursResponse>(`/admin/sessions/${sessionId}/remove-hours`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    listAuditLogs: (params: { page?: number; size?: number } = {}) =>
      request<AuditLogItem[]>(`/admin/audit-logs${toQuery(params)}`),
  },
};

