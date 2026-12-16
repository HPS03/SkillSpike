import type { Extension } from '@codemirror/state';
import { java } from '@codemirror/lang-java';
import { cpp } from '@codemirror/lang-cpp';
import { python } from '@codemirror/lang-python';
import { javascript } from '@codemirror/lang-javascript';

/** Syntax highlighting for a language id (C uses the C++ grammar). */
export function languageExtension(id: string): Extension {
  switch (id) {
    case 'cpp':
    case 'c':
      return cpp();
    case 'python':
      return python();
    case 'javascript':
      return javascript();
    default:
      return java();
  }
}
