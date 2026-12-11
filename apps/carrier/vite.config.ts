import { defineConfig } from "vite"
import react from "@vitejs/plugin-react"
import path from "node:path"

// base "./" so the built files load by relative path when hosted as an artifact
export default defineConfig({
  base: "./",
  plugins: [react()],
  resolve: { alias: { "@": path.resolve(__dirname, "src") } },
  build: { chunkSizeWarningLimit: 1500, assetsInlineLimit: 0 },
})
