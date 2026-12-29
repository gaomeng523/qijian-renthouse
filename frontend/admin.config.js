import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { gateway } from './demo/gateway.mjs'
export default defineConfig({
  root: 'admin',
  plugins: [
    vue(),
    {
      name: 'gateway',
      configureServer(s) {
        s.middlewares.use('/api', gateway)
      },
    },
  ],
  server: { port: 5173 },
  build: { outDir: '../dist/admin', emptyOutDir: true },
})
