/// <reference types="vitest/config" />
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { defineConfig } from "vite";

const apiTarget = process.env.API_PROXY_TARGET ?? "http://localhost:8080";

/**
 * The browser talks to /api on its own origin; the proxy forwards to the API. Dropping the
 * Origin header keeps these same-origin requests from being treated as cross-origin (CORS).
 */
const apiProxy = {
  "/api": {
    target: apiTarget,
    changeOrigin: true,
    configure: (proxy: {
      on: (event: "proxyReq", cb: (req: { removeHeader: (name: string) => void }) => void) => void;
    }) => {
      proxy.on("proxyReq", (req) => req.removeHeader("origin"));
    },
  },
};

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: apiProxy,
  },
  preview: {
    port: 4173,
    proxy: apiProxy,
  },
  test: {
    environment: "jsdom",
    globals: true,
    setupFiles: ["./src/test/setup.ts"],
    css: false,
  },
});
