import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src')
    }
  },
  server: {
    port: 5172,
    proxy: {
      '/agent/v1': {
        target: 'http://localhost:8081',
        changeOrigin: true,
        timeout: 300000,
        proxyTimeout: 300000,
        configure: (proxy) => {
          proxy.on('proxyReq', (proxyReq) => {
            proxyReq.removeHeader('origin')
          })
        }
      },
      '/finance/v1': {
        target: 'http://localhost:8082',
        changeOrigin: true,
        timeout: 300000,
        proxyTimeout: 300000
      },
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        timeout: 300000,
        proxyTimeout: 300000,
        configure: (proxy) => {
          proxy.on('proxyReq', (proxyReq) => {
            proxyReq.setHeader('X-Forwarded-Proto', 'http')
          })
        },
        rewrite: (path) => {
          if (path.startsWith('/api/v1')) return path
          return path.replace(/^\/api/, '')
        }
      }
    }
  }
})
