import { defineConfig } from "vite";
const backend = "http://localhost:8080";
export default defineConfig({
  server: {
    port: 5173,
    proxy: Object.fromEntries(
      ["/api", "/oauth2", "/login", "/logout"].map((path) => [
        path,
        { target: backend, changeOrigin: false },
      ]),
    ),
  },
});
