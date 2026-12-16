import type { Difficulty, Status } from '../types';

const STATUS_LABEL: Record<Status, string> = {
  PENDING: 'Pending',
  ACCEPTED: 'Accepted',
  WRONG_ANSWER: 'Wrong Answer',
  TIME_LIMIT_EXCEEDED: 'Time Limit Exceeded',
  MEMORY_LIMIT_EXCEEDED: 'Memory Limit Exceeded',
  RUNTIME_ERROR: 'Runtime Error',
  COMPILATION_ERROR: 'Compilation Error',
};

export function statusLabel(s: Status) {
  return STATUS_LABEL[s] ?? s;
}

export function StatusText({ status }: { status: Status }) {
  return <span className={status === 'ACCEPTED' ? 'ok' : 'bad'}>{statusLabel(status)}</span>;
}

export function DifficultyText({ d }: { d: Difficulty }) {
  return <span className={`diff ${d.toLowerCase()}`}>{d.charAt(0) + d.slice(1).toLowerCase()}</span>;
}

export function formatDate(iso: string) {
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

export function formatMemory(kb: number | null | undefined) {
  if (kb == null) return '—';
  return kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${kb} KB`;
}
