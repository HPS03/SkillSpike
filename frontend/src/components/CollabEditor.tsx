import { useEffect, useRef } from 'react';
import { EditorView, basicSetup } from 'codemirror';
import { keymap } from '@codemirror/view';
import { EditorState } from '@codemirror/state';
import { indentWithTab } from '@codemirror/commands';
import { languageExtension } from './editorLanguage';
import { oneDark } from '@codemirror/theme-one-dark';
import { yCollab } from 'y-codemirror.next';
import * as Y from 'yjs';
import type { Awareness } from 'y-protocols/awareness';

interface Props {
  ytext: Y.Text;
  awareness: Awareness;
  onRun?: () => void;
  onSubmit?: () => void;
  language: string;
}

/**
 * CodeMirror bound to a shared Y.Text: every keystroke is merged with everyone else's (CRDT),
 * and other people's cursors and selections are drawn live with their name and colour.
 */
export default function CollabEditor({ ytext, awareness, onRun, onSubmit, language }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const handlers = useRef({ onRun, onSubmit });
  handlers.current = { onRun, onSubmit };

  useEffect(() => {
    // Undo only your own edits, never someone else's.
    const undoManager = new Y.UndoManager(ytext);
    const view = new EditorView({
      parent: host.current!,
      state: EditorState.create({
        doc: ytext.toString(),
        extensions: [
          keymap.of([
            { key: 'Mod-Shift-Enter', preventDefault: true, run: () => { handlers.current.onSubmit?.(); return true; } },
            { key: 'Mod-Enter', preventDefault: true, run: () => { handlers.current.onRun?.(); return true; } },
            indentWithTab,
          ]),
          basicSetup,
          languageExtension(language),
          oneDark,
          EditorState.tabSize.of(4),
          yCollab(ytext, awareness, { undoManager }),
          EditorView.theme({
            '&': { height: '100%', fontSize: '14px' },
            '.cm-scroller': { fontFamily: 'var(--mono)' },
            // room for the name label above a cursor on the first line
            '.cm-content': { paddingTop: '14px' },
          }),
        ],
      }),
    });
    return () => {
      view.destroy();
      undoManager.destroy();
    };
  }, [ytext, awareness, language]);

  return <div className="editor" ref={host} />;
}
