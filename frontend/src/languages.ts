export interface LanguageOption {
  id: string;
  label: string;
}

/** Same ids as the backend's Language enum. */
export const LANGUAGES: LanguageOption[] = [
  { id: 'java', label: 'Java' },
  { id: 'cpp', label: 'C++' },
  { id: 'c', label: 'C' },
  { id: 'python', label: 'Python 3' },
  { id: 'javascript', label: 'JavaScript' },
];

export function languageLabel(id: string | null | undefined) {
  return LANGUAGES.find((l) => l.id === id)?.label ?? id ?? 'Java';
}

const PREF_KEY = 'skillspike.language';

export function preferredLanguage(): string {
  try {
    const v = localStorage.getItem(PREF_KEY);
    if (v && LANGUAGES.some((l) => l.id === v)) return v;
  } catch { /* storage unavailable */ }
  return 'java';
}

export function setPreferredLanguage(id: string) {
  try { localStorage.setItem(PREF_KEY, id); } catch { /* storage unavailable */ }
}
