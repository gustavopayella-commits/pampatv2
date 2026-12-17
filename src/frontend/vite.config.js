import { fileURLToPath, URL } from "node:url";
import react from "@vitejs/plugin-react";
import legacy from "@vitejs/plugin-legacy";
import { defineConfig } from "vite";

export default defineConfig({
  base: "./",
  logLevel: "error",

  plugins: [
    react(),
    legacy({
      targets: ["chrome >= 60"],
      renderLegacyChunks: true,
    }),
  ],

  build: {
    outDir: "dist",
    emptyOutDir: true,
    sourcemap: true,
    target: "chrome60",
    cssTarget: "chrome60",
  },

  resolve: {
    alias: [
      {
        find: "@",
        replacement: fileURLToPath(new URL("./src", import.meta.url)),
      },
    ],
  },
});
