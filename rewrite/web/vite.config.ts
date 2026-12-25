import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

const target = process.env.SUPPLY_API_TARGET ?? 'http://127.0.0.1:8091';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target,
        changeOrigin: true,
        ws: true,
      },
      '/health': {
        target,
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: true,
    restoreMocks: true,
  },
});
