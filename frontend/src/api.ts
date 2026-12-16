import type {
  AdminProblem, AuthResponse, LanguageInfo, Room, Dashboard, Page, ProblemDetail, ProblemListItem, Role, RunResponse,
  SubmissionDetail, SubmissionSummary, TestCase, User,
} from './types';

const TOKEN_KEY = 'skillspike.token';
const BASE = (import.meta.env.VITE_API_URL as string | undefined) ?? '';

let token: string | null = safeGet(TOKEN_KEY);
let onUnauthorized: (() => void) | null = null;

function safeGet(key: string): string | null {
  try { return localStorage.getItem(key); } catch { return null; }
}

export function setToken(t: string | null) {
  token = t;
  try {
    if (t) localStorage.setItem(TOKEN_KEY, t); else localStorage.removeItem(TOKEN_KEY);
  } catch { /* storage unavailable */ }
  cache.clear(); // solved flags etc. depend on who is logged in
}

export function getToken() { return token; }

export function setUnauthorizedHandler(fn: () => void) { onUnauthorized = fn; }

export class HttpError extends Error {
  constructor(public status: number, message: string, public fieldErrors?: Record<string, string>) {
    super(message);
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  let res: Response;
  try {
    res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new HttpError(0, 'Cannot reach the server. Is the backend running?');
  }
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  const data = text ? JSON.parse(text) : undefined;
  if (!res.ok) {
    if (res.status === 401 && token) onUnauthorized?.();
    throw new HttpError(res.status, data?.message ?? res.statusText, data?.fieldErrors);
  }
  return data as T;
}

// --- tiny GET cache: makes back/forward navigation and hover-prefetch instant
const cache = new Map<string, { at: number; promise: Promise<unknown> }>();
const TTL_MS = 30_000;

function cachedGet<T>(path: string): Promise<T> {
  const hit = cache.get(path);
  if (hit && Date.now() - hit.at < TTL_MS) return hit.promise as Promise<T>;
  const promise = request<T>('GET', path).catch((e) => { cache.delete(path); throw e; });
  cache.set(path, { at: Date.now(), promise });
  return promise;
}

export function invalidate(prefix = '') {
  for (const k of [...cache.keys()]) if (k.startsWith(prefix)) cache.delete(k);
}

function qs(params: Record<string, string | number | undefined | null>) {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) if (v !== undefined && v !== null && v !== '') p.set(k, String(v));
  const s = p.toString();
  return s ? `?${s}` : '';
}

export const api = {
  register: (username: string, email: string, password: string) =>
    request<AuthResponse>('POST', '/api/auth/register', { username, email, password }),
  login: (usernameOrEmail: string, password: string) =>
    request<AuthResponse>('POST', '/api/auth/login', { usernameOrEmail, password }),
  me: () => request<User>('GET', '/api/auth/me'),

  problems: (f: { difficulty?: string; category?: string; search?: string; page?: number; size?: number }) =>
    cachedGet<Page<ProblemListItem>>(`/api/problems${qs(f)}`),
  categories: () => cachedGet<string[]>('/api/problems/categories'),
  problem: (slug: string) => cachedGet<ProblemDetail>(`/api/problems/${encodeURIComponent(slug)}`),

  languages: () => cachedGet<LanguageInfo[]>('/api/languages'),
  run: (id: number, code: string, language: string, customInput?: string) =>
    request<RunResponse>('POST', `/api/problems/${id}/run`, { code, language, customInput }),
  submit: async (id: number, code: string, language: string) => {
    const r = await request<SubmissionDetail>('POST', `/api/problems/${id}/submit`, { code, language });
    invalidate('/api/problems');
    invalidate('/api/dashboard');
    invalidate('/api/submissions');
    return r;
  },
  problemSubmissions: (id: number, page = 0) =>
    request<Page<SubmissionSummary>>('GET', `/api/problems/${id}/submissions${qs({ page, size: 20 })}`),
  mySubmissions: (page = 0) => request<Page<SubmissionSummary>>('GET', `/api/submissions/me${qs({ page, size: 20 })}`),
  submission: (id: number) => request<SubmissionDetail>('GET', `/api/submissions/${id}`),
  dashboard: () => cachedGet<Dashboard>('/api/dashboard/me'),

  // collaboration rooms
  createRoom: (problemSlug?: string, title?: string, language?: string) =>
    request<Room>('POST', '/api/rooms', { problemSlug, title, language }),
  room: (code: string) => request<Room>('GET', `/api/rooms/${encodeURIComponent(code)}`),
  myRooms: () => request<Room[]>('GET', '/api/rooms/mine'),
  roomRun: (code: string, source: string, language: string, customInput?: string) =>
    request<RunResponse>('POST', `/api/rooms/${encodeURIComponent(code)}/run`, { code: source, language, customInput }),
  roomSubmit: async (code: string, source: string, language: string) => {
    const r = await request<SubmissionDetail>('POST', `/api/rooms/${encodeURIComponent(code)}/submit`, { code: source, language });
    invalidate('/api/problems');
    invalidate('/api/dashboard');
    return r;
  },

  // admin
  adminProblem: (id: number) => request<AdminProblem>('GET', `/api/admin/problems/${id}`),
  createProblem: (p: unknown) => request<AdminProblem>('POST', '/api/admin/problems', p).finally(() => invalidate()),
  updateProblem: (id: number, p: unknown) =>
    request<AdminProblem>('PUT', `/api/admin/problems/${id}`, p).finally(() => invalidate()),
  deleteProblem: (id: number) => request<void>('DELETE', `/api/admin/problems/${id}`).finally(() => invalidate()),
  addTest: (id: number, t: TestCase) => request<TestCase>('POST', `/api/admin/problems/${id}/testcases`, t),
  users: (page = 0) => request<Page<User>>('GET', `/api/users${qs({ page, size: 50 })}`),
  setRole: (id: number, role: Role) => request<User>('PATCH', `/api/users/${id}/role`, { role }),
  deleteUser: (id: number) => request<void>('DELETE', `/api/users/${id}`),
};
