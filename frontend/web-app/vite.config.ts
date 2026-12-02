import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, ".", "");
  const backendTarget = env.API_PROXY_TARGET || "http://localhost:8080";

  return {
    plugins: [react(), tailwindcss()],
    server: {
      proxy: {
        "/api": { target: backendTarget, changeOrigin: true },
        "/oauth2": { target: backendTarget, changeOrigin: true },
        "/login": { target: backendTarget, changeOrigin: true },
      },
    },
  };
});
