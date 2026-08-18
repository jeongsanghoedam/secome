import path from 'node:path';

import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    // tiptap 스키마 파싱이 DOM 을 쓴다 (DOMParser)
    environment: 'jsdom',
  },
  resolve: {
    alias: { '@': path.resolve(__dirname, 'src') },
  },
});
