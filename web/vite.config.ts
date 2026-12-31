import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { defineConfig, type Plugin } from "vite";
import react from "@vitejs/plugin-react";
import stylex from "@stylexjs/unplugin";

const webDir = path.dirname(fileURLToPath(import.meta.url));
const astryxDir = path.resolve(webDir, "../packages/astryx-ui/src");
const webNodeModules = path.resolve(webDir, "node_modules");
const wasmDir = path.resolve(webDir, "../target/wasm-pkg");

const distDir = path.resolve(webDir, "dist");

function inlineExtraStylexAsset(): Plugin {
  return {
    name: "astryx-inline-stylex-css",
    enforce: "post",
    closeBundle(): void {
      const htmlPath = path.join(distDir, "index.html");
      const stylexCssPath = path.join(distDir, "assets", "stylex.css");
      if (!fs.existsSync(htmlPath) || !fs.existsSync(stylexCssPath)) {
        return;
      }
      const css = fs.readFileSync(stylexCssPath, "utf-8");
      const html = fs.readFileSync(htmlPath, "utf-8");
      if (css.trim() && !html.includes(css)) {
        fs.writeFileSync(htmlPath, html.replace("</head>", `<style>${css}</style></head>`), "utf-8");
      }
      fs.rmSync(stylexCssPath, { force: true });
    },
  };
}

export default defineConfig({
  base: "./",
  plugins: [
    stylex.vite({
      useCSSLayers: false,
      treeshake: {
        definedConsts: true,
      },
      aliases: {
        "@dontkwo/astryx-ui/tokens.stylex": [path.join(astryxDir, "tokens.stylex.ts")],
        "@dontkwo/astryx-ui/*": [path.join(astryxDir, "*")],
        "@dontkwo/astryx-ui": [path.join(astryxDir, "index.ts")],
      },
      unstable_moduleResolution: {
        type: "commonJS",
        rootDir: webDir,
      },
    }),
    react(),
    inlineExtraStylexAsset(),
  ],
  server: {
    host: "127.0.0.1",
    port: 5174,
  },
  resolve: {
    alias: [
      {
        find: /^@dontkwo\/astryx-ui\/tokens\.css$/,
        replacement: path.join(astryxDir, "themeTokens.css"),
      },
      {
        find: /^@dontkwo\/astryx-ui\/(.+)$/,
        replacement: path.join(astryxDir, "$1"),
      },
      {
        find: /^@dontkwo\/astryx-ui$/,
        replacement: path.join(astryxDir, "index.ts"),
      },
      {
        find: /^react$/,
        replacement: path.join(webNodeModules, "react"),
      },
      {
        find: /^react-dom$/,
        replacement: path.join(webNodeModules, "react-dom"),
      },
      {
        find: /^@autospanish\/wasm$/,
        replacement: path.join(wasmDir, "spanish_wasm.js"),
      },
      {
        find: /^@stylexjs\/stylex$/,
        replacement: path.join(webNodeModules, "@stylexjs/stylex"),
      },
    ],
  },
  build: {
    outDir: "dist",
    emptyOutDir: true,
  },
});
