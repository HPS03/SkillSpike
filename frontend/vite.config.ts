import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/collab': { target: 'ws://localhost:1234', ws: true },
    },
  },
  build: {
    target: 'es2022',
    rollupOptions: {
      output: {
        // Keep the heavy editor in its own chunk so the problem list loads instantly.
        manualChunks: {
          editor: ['codemirror', '@codemirror/lang-java', '@codemirror/theme-one-dark'],
          collab: ['yjs', 'y-websocket', 'y-codemirror.next'],
          markdown: ['marked', 'dompurify'],
        },
      },
    },
  },
});
