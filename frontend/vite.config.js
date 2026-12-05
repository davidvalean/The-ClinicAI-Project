import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // The backend allows CORS only from http://localhost:5173, so keep this port fixed.
    port: 5173,
    strictPort: true,
  },
})
