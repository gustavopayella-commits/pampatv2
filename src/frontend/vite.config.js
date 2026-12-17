import { fileURLToPath, URL } from "node:url";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";
export default defineConfig({
  base: "./",
  logLevel: "error",
  build: { outDir: "dist", emptyOutDir: true, sourcemap: false },
  plugins: [react()],
  resolve: { alias: [{ find: "@", replacement: fileURLToPath(new URL("./src", import.meta.url)) }] },
});
