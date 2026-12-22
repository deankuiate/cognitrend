import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In dev, forward /api to the Spring Boot API so the browser never hits CORS.
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy: { "/api": "http://localhost:8080" } },
});
