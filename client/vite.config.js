import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Security headers for the production preview server (`npm run preview`).
// The dev server cannot use a strict CSP because Vite injects inline scripts for hot reload.
const securityHeaders = {
  'Content-Security-Policy':
    "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; " +
    "font-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'",
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=()',
}

// The API is proxied under the same origin, so the HttpOnly SameSite=Strict cookie just works.
const apiProxy = { '/api': { target: 'http://localhost:8081', changeOrigin: true } }

export default defineConfig({
  plugins: [react()],
  server: { port: 3000, proxy: apiProxy },
  preview: { port: 3000, proxy: apiProxy, headers: securityHeaders },
  build: { sourcemap: false },
})
