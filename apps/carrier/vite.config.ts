import { defineConfig } from "vite";
import react from "@vitejs/plugin-react-swc";
import path from "node:path";

// Port 8082: the dealer app runs on 8080 and the API on 8081.
export default defineConfig({
  server: { host: "::", port: 8082 },
  preview: { port: 8082 },
  plugins: [react()],
  resolve: {
    alias: { "@": path.resolve(__dirname, "./src") },
  },
});
