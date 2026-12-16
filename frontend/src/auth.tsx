import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, getToken, setToken, setUnauthorizedHandler } from './api';
import type { User } from './types';

interface AuthState {
  user: User | null;
  ready: boolean;
  login: (id: string, password: string) => Promise<void>;
  register: (username: string, email: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);
const USER_KEY = 'skillspike.user';

function cachedUser(): User | null {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? (JSON.parse(raw) as User) : null;
  } catch {
    return null;
  }
}

function storeUser(u: User | null) {
  try {
    if (u) localStorage.setItem(USER_KEY, JSON.stringify(u)); else localStorage.removeItem(USER_KEY);
  } catch { /* storage unavailable */ }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  // Show the cached user immediately (no flash of "logged out"), then confirm with the server.
  const [user, setUser] = useState<User | null>(() => (getToken() ? cachedUser() : null));
  const [ready, setReady] = useState(!getToken());

  const logout = useCallback(() => {
    setToken(null);
    storeUser(null);
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (!getToken()) return;
    api.me()
      .then((u) => { setUser(u); storeUser(u); })
      .catch(() => logout())
      .finally(() => setReady(true));
  }, [logout]);

  const value = useMemo<AuthState>(() => ({
    user,
    ready,
    logout,
    login: async (id, password) => {
      const r = await api.login(id, password);
      setToken(r.token);
      storeUser(r.user);
      setUser(r.user);
    },
    register: async (username, email, password) => {
      const r = await api.register(username, email, password);
      setToken(r.token);
      storeUser(r.user);
      setUser(r.user);
    },
  }), [user, ready, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
