import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true, // Keycloak n'accepte que http://localhost:5173
    // Toutes les requêtes /api passent par la gateway
    proxy: {
      '/api': 'http://localhost:8888',
    },
  },
})
