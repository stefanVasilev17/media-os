/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

/** Written for node:test; run them with `npm run test:node`. */
const NODE_TESTS = [
  'src/components/DirectorShotChat.history.test.mjs',
  'src/components/universalSceneChatMode.test.mjs',
  'src/pages/PackageShotWorkspace.contract.test.mjs'
];

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': 'http://localhost:8080'
    }
  },
  test: {
    include: ['src/**/*.test.{ts,tsx,mjs}'],
    exclude: NODE_TESTS
  }
});
