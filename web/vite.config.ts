import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  // node_modules is a folder link to outside OneDrive (tools/setup.ps1); keep paths under web/ so Vite serves them
  resolve: { preserveSymlinks: true },
  server: {
    port: 5180,
    strictPort: true,
    // Also listen on the local network, so a phone on the same Wi-Fi can open http://<this PC's address>:5180
    host: true,
    // The Laravel backend (android/tools/backend.ps1 runs it on 127.0.0.1:8000)
    proxy: { '/api': 'http://127.0.0.1:8000' },
  },
  test: { environment: 'node' },
})
