import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// CLOUD / same-container (default for `npm run build` in Docker):
//   Leave VITE_API_BASE unset. The UI calls "/api/..." on the same host (ALB or :8080).
//
// LOCAL split-dev (UI on :5173, API on :8080) — switch back when needed:
//   1) Uncomment the `server: { ... }` block below
//   2) cd frontend && npm run dev
//   3) Open http://localhost:5173 (Vite proxies /api → localhost:8080)
//   Optional: $env:VITE_API_BASE = "http://localhost:8080" if you prefer no proxy

export default defineConfig({
  plugins: [react()],
  // --- LOCALhost Vite proxy (commented for cloud same-origin builds) ---
  // server: {
  //   port: 5173,
  //   proxy: {
  //     "/api": {
  //       target: "http://localhost:8080",
  //       changeOrigin: true,
  //       timeout: 600000,
  //       proxyTimeout: 600000,
  //     },
  //   },
  // },
});
