import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { api, setUnauthorizedListener, tokenStore } from "../api/client";
import type { AuthResponse, User } from "../api/types";

export interface AuthState {
  user: User | null;
  loading: boolean;
  isStaff: boolean;
  isAdmin: boolean;
  login: (email: string, password: string) => Promise<User>;
  register: (name: string, email: string, password: string) => Promise<User>;
  logout: () => void;
}

// eslint-disable-next-line react-refresh/only-export-components
export const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(() => tokenStore.get() !== null);

  const logout = useCallback(() => {
    tokenStore.set(null);
    setUser(null);
    qc.clear();
  }, [qc]);

  useEffect(() => {
    setUnauthorizedListener(logout);
    return () => setUnauthorizedListener(null);
  }, [logout]);

  useEffect(() => {
    if (!tokenStore.get()) return;
    const controller = new AbortController();
    api<User>("/api/v1/auth/me", { signal: controller.signal })
      .then(setUser)
      .catch(() => {
        if (!controller.signal.aborted) tokenStore.set(null);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, []);

  const accept = useCallback((res: AuthResponse) => {
    tokenStore.set(res.token);
    setUser(res.user);
    return res.user;
  }, []);

  const login = useCallback(
    async (email: string, password: string) =>
      accept(
        await api<AuthResponse>("/api/v1/auth/login", {
          method: "POST",
          body: { email, password },
        }),
      ),
    [accept],
  );

  const register = useCallback(
    async (name: string, email: string, password: string) =>
      accept(
        await api<AuthResponse>("/api/v1/auth/register", {
          method: "POST",
          body: { name, email, password },
        }),
      ),
    [accept],
  );

  const value = useMemo<AuthState>(
    () => ({
      user,
      loading,
      isStaff: user?.role === "ADMIN" || user?.role === "AGENT",
      isAdmin: user?.role === "ADMIN",
      login,
      register,
      logout,
    }),
    [user, loading, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
