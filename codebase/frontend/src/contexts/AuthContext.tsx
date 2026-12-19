"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import type { ReactNode } from "react";
import { useRouter } from "next/navigation";
import { ApiClientError, apiClient } from "@/lib/api-client";
import type { LoginRequest, UserSummary } from "@/types/api";

const TOKEN_STORAGE_KEY = "cuiudo_access_token";
const AUTH_MODE = process.env.NEXT_PUBLIC_AUTH_MODE ?? "BEARER";
const COOKIE_AUTH_ENABLED = AUTH_MODE === "COOKIE_HTTPONLY";

type AuthContextValue = {
  user: UserSummary | null;
  token: string | null;
  isLoading: boolean;
  login: (credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<UserSummary | null>;
  syncUser: (currentUser: UserSummary) => void;
};

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [user, setUser] = useState<UserSummary | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const clearSession = useCallback(() => {
    if (!COOKIE_AUTH_ENABLED) {
      window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
    setToken(null);
    setUser(null);
  }, []);

  const refreshUser = useCallback(async (): Promise<UserSummary | null> => {
    if (!COOKIE_AUTH_ENABLED) {
      const storedToken = window.localStorage.getItem(TOKEN_STORAGE_KEY);
      if (!storedToken) {
        setToken(null);
        setUser(null);
        return null;
      }
      setToken(storedToken);
    }

    try {
      const currentUser = await apiClient.auth.me();
      setUser(currentUser);
      return currentUser;
    } catch (error) {
      if (error instanceof ApiClientError && error.status === 401) {
        clearSession();
        router.replace("/login");
      }
      throw error;
    }
  }, [clearSession, router]);

  const syncUser = useCallback((currentUser: UserSummary) => {
    setUser((previousUser) => {
      if (!previousUser || previousUser.id !== currentUser.id) return previousUser;
      if (previousUser.status === currentUser.status && previousUser.bloqueios === currentUser.bloqueios) {
        return previousUser;
      }
      return currentUser;
    });
  }, []);

  useEffect(() => {
    let active = true;

    if (!COOKIE_AUTH_ENABLED) {
      const storedToken = window.localStorage.getItem(TOKEN_STORAGE_KEY);
      if (!storedToken) {
        setIsLoading(false);
        return () => { active = false; };
      }
      setToken(storedToken);
    }

    apiClient.auth.me()
      .then((currentUser) => {
        if (active) setUser(currentUser);
      })
      .catch((error: unknown) => {
        if (!active) return;
        if (error instanceof ApiClientError && error.status === 401) {
          clearSession();
          if (!COOKIE_AUTH_ENABLED) router.replace("/login");
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => { active = false; };
  }, [clearSession, router]);

  const login = useCallback(async (credentials: LoginRequest) => {
    const response = await apiClient.auth.login(credentials);
    if (COOKIE_AUTH_ENABLED) {
      setToken(null);
      setUser(response.usuario);
      return;
    }
    if (!response.token) {
      throw new Error("O servidor não retornou um token de autenticação.");
    }
    window.localStorage.setItem(TOKEN_STORAGE_KEY, response.token);
    setToken(response.token);
    setUser(response.usuario);
  }, []);

  const logout = useCallback(async () => {
    try {
      if (COOKIE_AUTH_ENABLED || window.localStorage.getItem(TOKEN_STORAGE_KEY)) {
        await apiClient.auth.logout();
      }
    } finally {
      clearSession();
      router.replace("/login");
    }
  }, [clearSession, router]);

  const value = useMemo<AuthContextValue>(() => ({
    user,
    token,
    isLoading,
    login,
    logout,
    refreshUser,
    syncUser,
  }), [user, token, isLoading, login, logout, refreshUser, syncUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth deve ser utilizado dentro de AuthProvider.");
  }
  return context;
}
