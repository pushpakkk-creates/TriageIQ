import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
const backend = process.env.VITE_API_PROXY_TARGET || 'http://localhost:8080';
export default defineConfig({
  plugins: [react()],
  define: { global: 'globalThis' },
  server: {
    port: 5173,
    proxy: Object.fromEntries(['/api', '/tickets', '/agent', '/admin', '/oauth2/authorization/google', '/login/oauth2/code/google', '/ws'].map(path => [path, { target: backend, changeOrigin: true, ws: path === '/ws' }]))
  }
});
