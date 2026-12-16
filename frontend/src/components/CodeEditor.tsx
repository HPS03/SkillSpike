import { useEffect, useRef } from 'react';
import { EditorView, basicSetup } from 'codemirror';
import { keymap } from '@codemirror/view';
import { EditorState } from '@codemirror/state';
import { indentWithTab } from '@codemirror/commands';
import { languageExtension } from './editorLanguage';
import { oneDark } from '@codemirror/theme-one-dark';

interface Props {
  value: string;
  onChange?: (v: string) => void;
  readOnly?: boolean;
  /** Ctrl/Cmd+Enter */
  onRun?: () => void;
  /** Ctrl/Cmd+Shift+Enter */
  onSubmit?: () => void;
  minHeight?: string;
  /** language id: java, cpp, c, python, javascript */
  language?: string;
}

/** Thin wrapper around CodeMirror 6 (much lighter than Monaco). */
export default function CodeEditor({ value, onChange, readOnly = false, onRun, onSubmit, minHeight, language = 'java' }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const view = useRef<EditorView | null>(null);
  const handlers = useRef({ onChange, onRun, onSubmit });
  handlers.current = { onChange, onRun, onSubmit };

  useEffect(() => {
    const v = new EditorView({
      parent: host.current!,
      state: EditorState.create({
        doc: value,
        extensions: [
          basicSetup,
          languageExtension(language),
          oneDark,
          EditorState.tabSize.of(4),
          EditorState.allowMultipleSelections.of(true),
          EditorState.readOnly.of(readOnly),
          EditorView.editable.of(!readOnly),
          keymap.of([
            { key: 'Mod-Shift-Enter', preventDefault: true, run: () => { handlers.current.onSubmit?.(); return true; } },
            { key: 'Mod-Enter', preventDefault: true, run: () => { handlers.current.onRun?.(); return true; } },
            indentWithTab,
          ]),
          EditorView.updateListener.of((u) => {
            if (u.docChanged) handlers.current.onChange?.(u.state.doc.toString());
          }),
          EditorView.theme({
            '&': { height: '100%', fontSize: '14px', minHeight: minHeight ?? 'auto' },
            '.cm-scroller': { fontFamily: 'var(--mono)' },
          }),
        ],
      }),
    });
    view.current = v;
    return () => v.destroy();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [readOnly, language]);

  // Replace the document when `value` changes from outside (e.g. "Reset code").
  useEffect(() => {
    const v = view.current;
    if (v && v.state.doc.toString() !== value) {
      v.dispatch({ changes: { from: 0, to: v.state.doc.length, insert: value } });
    }
  }, [value]);

  return <div className="editor" ref={host} />;
}
