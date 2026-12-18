import React from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import "./styles/themeTokens.css";
import "./styles/app.css";

const rootEl = document.getElementById("root");
if (rootEl) {
  createRoot(rootEl).render(
    <React.StrictMode>
      <App />
    </React.StrictMode>,
  );
}
