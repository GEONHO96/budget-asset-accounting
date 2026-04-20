import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'node:path'

// Vite dev server 는 5173 에 뜨고, 백엔드는 9090 에 있음.
// CORS 설정을 백엔드에서 건드리지 않기 위해 /api 요청은 Vite proxy 로 백엔드에 전달.
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src'),
    },
  },
  server: {
    port: 5174,  // 5173 은 다른 프로젝트 Vite 가 점유하는 경우가 흔해 분리
    proxy: {
      '/api': {
        target: 'http://localhost:9090',
        changeOrigin: true,
      },
    },
  },
})
