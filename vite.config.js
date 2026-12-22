import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { viteSingleFile } from 'vite-plugin-singlefile'

// 说明：已启用 viteSingleFile，npm run build 会把 JS/CSS 全部内联进 dist/index.html，
// 生成一个可以直接双击打开、也可以发到手机浏览器查看的单文件网页。
export default defineConfig({
  base: './',
  plugins: [vue(), viteSingleFile()],
  build: {
    cssCodeSplit: false,
    assetsInlineLimit: 100000000,
    chunkSizeWarningLimit: 5000,
    rollupOptions: {
      output: {
        inlineDynamicImports: true
      }
    }
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    open: true
  }
})