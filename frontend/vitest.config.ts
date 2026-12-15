import { defineConfig } from 'vitest/config';

// Config separat de vite.config.ts, ca testele să nu încarce pluginurile de build (PWA, Tailwind).
// Mediul `node` ajunge: testele acoperă IndexedDB (prin fake-indexeddb) și motorul de sincronizare,
// fără randare React.
export default defineConfig({
  test: {
    environment: 'node',
    include: ['src/**/*.test.{ts,tsx}'],
    restoreMocks: true,
  },
});
