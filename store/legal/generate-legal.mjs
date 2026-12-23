#!/usr/bin/env node
// Generates Vela TV's Privacy Policy and Terms & Conditions with
// nisrulz/app-privacy-policy-generator (https://github.com/nisrulz/app-privacy-policy-generator).
//
// The script serves the generator's built site locally, drives its real wizard in headless
// Chrome/Edge through the DevTools protocol, exports the HTML and Markdown it produces,
// merges the Vela TV specific disclosures from *-addendum.md and writes:
//   - docs/legal/*.html + *.md  (ready to publish with GitHub Pages or any static host)
//   - app/src/main/assets/legal/*.md  (shown inside the app under Legal)
//
// Usage:
//   node store/legal/generate-legal.mjs
//
// Environment:
//   VELA_LEGAL_GENERATOR  path to a clone of nisrulz/app-privacy-policy-generator
//                         (default: <temp>/opencode/play-tools/app-privacy-policy-generator)
//   VELA_LEGAL_BROWSER    path to a Chromium-based browser (default: Chrome, then Edge)

import { createServer } from "node:http";
import { spawn, spawnSync } from "node:child_process";
import { readFile, writeFile, mkdir, mkdtemp, rm } from "node:fs/promises";
import { existsSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, "..", "..");
const config = JSON.parse(await readFile(path.join(HERE, "config.json"), "utf8"));
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const log = (message) => console.log(`[legal] ${message}`);

const GENERATOR_DIR =
  process.env.VELA_LEGAL_GENERATOR ||
  path.join(tmpdir(), "opencode", "play-tools", "app-privacy-policy-generator");
const PUBLIC_DIR = path.join(GENERATOR_DIR, "public");

if (!existsSync(path.join(PUBLIC_DIR, "index.html"))) {
  console.error(
    `app-privacy-policy-generator was not found at ${GENERATOR_DIR}.\n` +
      "Clone it first (git clone --depth 1 https://github.com/nisrulz/app-privacy-policy-generator) " +
      "and point VELA_LEGAL_GENERATOR at the clone.",
  );
  process.exit(1);
}

function findBrowser() {
  const candidates = [
    process.env.VELA_LEGAL_BROWSER,
    "C:/Program Files/Google/Chrome/Application/chrome.exe",
    "C:/Program Files (x86)/Google/Chrome/Application/chrome.exe",
    "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe",
    "C:/Program Files/Microsoft/Edge/Application/msedge.exe",
    "/usr/bin/google-chrome",
    "/usr/bin/chromium",
    "/usr/bin/chromium-browser",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
  ].filter(Boolean);
  const found = candidates.find((candidate) => existsSync(candidate));
  if (!found) throw new Error("No Chromium-based browser found; set VELA_LEGAL_BROWSER.");
  return found;
}

// ---------------------------------------------------------------------------
// Tiny static file server for the generator's public/ folder
// ---------------------------------------------------------------------------
const MIME = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".ico": "image/x-icon",
  ".webmanifest": "application/manifest+json",
  ".txt": "text/plain; charset=utf-8",
  ".xml": "application/xml",
  ".woff": "font/woff",
  ".woff2": "font/woff2",
};

function startStaticServer() {
  const server = createServer(async (req, res) => {
    try {
      const url = new URL(req.url, "http://127.0.0.1");
      let rel = decodeURIComponent(url.pathname);
      if (rel.endsWith("/")) rel += "index.html";
      const file = path.resolve(PUBLIC_DIR, "." + rel);
      if (!file.startsWith(path.resolve(PUBLIC_DIR))) {
        res.writeHead(403);
        res.end("forbidden");
        return;
      }
      const data = await readFile(file);
      res.writeHead(200, {
        "content-type": MIME[path.extname(file).toLowerCase()] || "application/octet-stream",
        "cache-control": "no-store",
      });
      res.end(data);
    } catch {
      res.writeHead(404, { "content-type": "text/plain" });
      res.end("not found");
    }
  });
  return new Promise((resolve) => {
    server.listen(0, "127.0.0.1", () => resolve(server));
  });
}

// ---------------------------------------------------------------------------
// Minimal Chrome DevTools Protocol client
// ---------------------------------------------------------------------------
async function openBrowser() {
  const browser = findBrowser();
  const profile = await mkdtemp(path.join(tmpdir(), "vela-legal-browser-"));
  const child = spawn(
    browser,
    [
      "--headless=new",
      "--window-size=1400,1000",
      "--disable-gpu",
      "--no-first-run",
      "--no-default-browser-check",
      "--disable-extensions",
      "--disable-background-networking",
      "--disable-sync",
      "--remote-debugging-port=0",
      "--remote-allow-origins=*",
      `--user-data-dir=${profile}`,
      "about:blank",
    ],
    { stdio: "ignore" },
  );

  const portFile = path.join(profile, "DevToolsActivePort");
  let port = 0;
  for (let attempt = 0; attempt < 100 && !port; attempt++) {
    try {
      const [firstLine] = (await readFile(portFile, "utf8")).split(/\r?\n/);
      port = Number(firstLine);
    } catch {
      await sleep(150);
    }
  }
  if (!port) throw new Error("The headless browser did not expose a DevTools port.");

  const targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
  const page = targets.find((target) => target.type === "page");
  if (!page) throw new Error("No page target found in the headless browser.");

  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    ws.addEventListener("open", resolve, { once: true });
    ws.addEventListener("error", () => reject(new Error("DevTools WebSocket failed.")), {
      once: true,
    });
  });

  let nextId = 1;
  const pending = new Map();
  ws.addEventListener("message", (event) => {
    const message = JSON.parse(event.data);
    if (!message.id) {
      // Dismiss native confirm/alert dialogs so they can never block the renderer.
      if (message.method === "Page.javascriptDialogOpening") {
        ws.send(
          JSON.stringify({
            id: nextId++,
            method: "Page.handleJavaScriptDialog",
            params: { accept: false },
          }),
        );
      }
      if (process.env.VELA_LEGAL_DEBUG && ["Runtime.exceptionThrown", "Page.javascriptDialogOpening", "Runtime.consoleAPICalled", "Inspector.targetCrashed"].includes(message.method)) {
        log(`page event ${message.method}: ${JSON.stringify(message.params).slice(0, 400)}`);
      }
      return;
    }
    const request = pending.get(message.id);
    if (!request) return;
    pending.delete(message.id);
    if (message.error) request.reject(new Error(JSON.stringify(message.error)));
    else request.resolve(message.result);
  });

  function send(method, params = {}) {
    return new Promise((resolve, reject) => {
      const id = nextId++;
      const timer = setTimeout(() => {
        pending.delete(id);
        reject(new Error(`DevTools command timed out: ${method}`));
      }, 30000);
      pending.set(id, {
        resolve: (value) => {
          clearTimeout(timer);
          resolve(value);
        },
        reject: (error) => {
          clearTimeout(timer);
          reject(error);
        },
      });
      ws.send(JSON.stringify({ id, method, params }));
    });
  }

  async function evaluate(expression) {
    const result = await send("Runtime.evaluate", {
      expression,
      awaitPromise: true,
      returnByValue: true,
    });
    if (result.exceptionDetails) {
      const detail =
        result.exceptionDetails.exception?.description || result.exceptionDetails.text;
      throw new Error(`Page evaluation failed: ${detail}\n${expression.slice(0, 240)}`);
    }
    return result.result?.value;
  }

  async function close() {
    try {
      ws.close();
    } catch {}
    try {
      child.kill();
    } catch {}
    // Make sure no helper processes linger on Windows.
    if (process.platform === "win32" && child.pid) {
      spawnSync("taskkill", ["/pid", String(child.pid), "/T", "/F"], { stdio: "ignore" });
    }
    await sleep(300);
    await rm(profile, { recursive: true, force: true }).catch(() => {});
  }

  return { send, evaluate, close };
}

// ---------------------------------------------------------------------------
// Wizard automation
// ---------------------------------------------------------------------------
async function waitFor(evaluate, expression, label, timeoutMs = 20000) {
  const deadline = Date.now() + timeoutMs;
  let lastError = null;
  while (Date.now() < deadline) {
    try {
      if (await evaluate(expression)) return;
    } catch (error) {
      lastError = error;
    }
    await sleep(100);
  }
  throw new Error(`Timed out waiting for ${label}${lastError ? `: ${lastError.message}` : ""}`);
}

function domHelpers(evaluate) {
  async function click(selector) {
    const clicked = await evaluate(`(() => {
      const el = document.querySelector(${JSON.stringify(selector)});
      if (!el) return false;
      el.scrollIntoView({ block: "center" });
      el.click();
      return true;
    })()`);
    if (!clicked) throw new Error(`Element not found: ${selector}`);
    if (process.env.VELA_LEGAL_DEBUG) {
      const state = await evaluate(`(() => {
        const el = document.querySelector(${JSON.stringify(selector)});
        return JSON.stringify({
          tag: el?.tagName, checked: el?.checked, disabled: el?.disabled,
          text: el?.textContent?.trim().slice(0, 40),
          checks: [...document.querySelectorAll("input[type=checkbox]")].map((c) => c.id + "=" + c.checked),
          step: document.querySelector(".wizard-step h2")?.textContent?.trim().slice(0, 60),
        });
      })()`);
      log(`click ${selector} -> ${state}`);
    }
    await sleep(200);
  }

  async function clickRadio(container, value) {
    // Vue binds :value as a DOM property, so the value attribute is not always present.
    if (process.env.VELA_LEGAL_DEBUG) {
      const options = await evaluate(
        `JSON.stringify([...document.querySelectorAll(${JSON.stringify(container + " input[type=radio]")})].map((input) => String(input.value)))`,
      );
      log(`${container} radios: ${options}`);
    }
    const clicked = await evaluate(`(() => {
      const el = [...document.querySelectorAll(${JSON.stringify(container + " input[type=radio]")})]
        .find((input) => String(input.value) === ${JSON.stringify(String(value))});
      if (!el) return false;
      el.checked = true;
      el.dispatchEvent(new Event("change", { bubbles: true }));
      return true;
    })()`);
    if (!clicked) throw new Error(`Radio with value ${value} not found in ${container}`);
    await sleep(200);
  }

  async function setCheckbox(selector, checked) {
    const result = await evaluate(`(() => {
      const el = document.querySelector(${JSON.stringify(selector)});
      if (!el) return "missing";
      if (el.checked === ${checked ? "true" : "false"}) return "already";
      el.scrollIntoView({ block: "center" });
      el.click();
      return "toggled";
    })()`);
    if (result === "missing") throw new Error(`Checkbox not found: ${selector}`);
    await sleep(200);
  }

  async function setInput(selector, value) {
    const ok = await evaluate(`(() => {
      const el = document.querySelector(${JSON.stringify(selector)});
      if (!el) return false;
      const proto = el instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      const setter = Object.getOwnPropertyDescriptor(proto, "value").set;
      setter.call(el, ${JSON.stringify(String(value))});
      el.dispatchEvent(new Event("input", { bubbles: true }));
      el.dispatchEvent(new Event("change", { bubbles: true }));
      el.blur();
      return true;
    })()`);
    if (!ok) throw new Error(`Input not found: ${selector}`);
    await sleep(200);
  }

  async function next(step, nextStep) {
    await waitFor(
      evaluate,
      `(() => { const b = document.querySelector("#step-${step} .wizard-dock-actions button"); return !!b && !b.disabled; })()`,
      `Next button on step ${step}`,
    );
    await click(`#step-${step} .wizard-dock-actions button`);
    await waitFor(evaluate, `!!document.querySelector("#step-${nextStep}")`, `step ${nextStep}`);
  }

  async function openDocCard(title) {
    const ok = await evaluate(`(() => {
      const card = [...document.querySelectorAll("#step-9 .wizard-doc-card")]
        .find((el) => el.textContent.includes(${JSON.stringify(title)}));
      if (!card) return false;
      card.click();
      return true;
    })()`);
    if (!ok) throw new Error(`Document card not found: ${title}`);
    await sleep(250);
  }

  async function exportDoc(modalSelector, textareaSelector, format) {
    const ok = await evaluate(`(() => {
      const modal = document.querySelector(${JSON.stringify(modalSelector)});
      if (!modal) return false;
      const button = [...modal.querySelectorAll(".export-actions button")]
        .find((el) => el.textContent.trim() === ${JSON.stringify(format)});
      if (!button) return false;
      button.click();
      return true;
    })()`);
    if (!ok) throw new Error(`${format} export button not found in ${modalSelector}`);
    const isHtml = format === "HTML";
    await waitFor(
      evaluate,
      `(() => { const t = document.querySelector(${JSON.stringify(textareaSelector)}); if (!t || !t.value) return false; return ${isHtml} ? t.value.trimStart().startsWith("<!DOCTYPE") : !t.value.trimStart().startsWith("<!DOCTYPE"); })()`,
      `${format} export of ${modalSelector}`,
    );
    await sleep(150);
    return evaluate(`document.querySelector(${JSON.stringify(textareaSelector)}).value`);
  }

  async function closeModal(modalSelector) {
    await click(`${modalSelector} .delete`);
    await waitFor(
      evaluate,
      `!document.querySelector(${JSON.stringify(modalSelector)}).classList.contains("is-active")`,
      `${modalSelector} to close`,
    );
  }

  return { click, clickRadio, setCheckbox, setInput, next, openDocCard, exportDoc, closeModal };
}

async function runWizard(baseUrl) {
  const session = await openBrowser();
  const { send, evaluate } = session;
  try {
    log("browser connected; loading generator");
    await send("Page.enable");
    await send("Page.navigate", { url: baseUrl });
    // The static HTML ships the uncompiled Vue template, so wait until Vue has mounted
    // (v-cloak removed and only the active step rendered) before clicking anything.
    await waitFor(
      evaluate,
      `(() => {
        const app = document.querySelector("#app");
        return !!app && !app.hasAttribute("v-cloak") && !document.querySelector("#step-2")
          && !document.body.textContent.includes("[[ translate");
      })()`,
      "the generator wizard to mount",
      30000,
    );
    log("generator loaded");
    const dom = domHelpers(evaluate);
    await send("Runtime.enable");

    // Step 1 -> 2
    await dom.click(".start-btn");
    await waitFor(evaluate, `!!document.querySelector("#step-2")`, "step 2");
    log("step 2: app basics");

    // Step 2: policy type, app name, contact email
    const policyValues = { "No Tracking": "2", Simple: "1", GDPR: "3" };
    const policyValue = policyValues[config.policyType];
    if (!policyValue) throw new Error(`Unsupported policyType: ${config.policyType}`);
    await dom.clickRadio("#step-2", policyValue);
    await dom.setInput("#appName", config.appName);
    await dom.setInput("#appContact", config.contactEmail);
    await dom.next(2, 3);

    // Step 3: effective date + age of digital consent
    log("step 3: policy details");
    await dom.setInput("#effectiveFromDate", config.effectiveDate);
    await dom.setInput("#ageOfDigitalConsent", config.ageOfDigitalConsent);
    await dom.next(3, 4);

    // Step 4: app type (Free)
    log("step 4: app type");
    await dom.clickRadio("#step-4", config.appType);
    await dom.next(4, config.policyType === "No Tracking" ? 6 : 5);

    // Step 5 is skipped by the generator for the No Tracking policy.
    if (config.policyType !== "No Tracking") {
      throw new Error("This script only automates the No Tracking policy path.");
    }

    // Step 6: platform (Android)
    log("step 6: platform");
    await dom.setCheckbox(`#platform-${config.platform.toLowerCase()}`, true);
    await dom.next(6, 7);

    // Step 7: owner (Individual) + developer name
    log("step 7: policy owner");
    await dom.clickRadio("#step-7", config.ownerType);
    if (config.ownerType === "Individual") {
      await dom.setInput("#devName", config.developerName);
    } else {
      await dom.setInput("#companyName", config.developerName);
    }
    await dom.next(7, 9);

    // Step 9: export Privacy Policy and Terms & Conditions (HTML + Markdown)
    log("step 9: exporting documents");
    const docs = {};

    await dom.openDocCard("Privacy Policy");
    const privacyModal = "#modal-privacy-no-tracking";
    await waitFor(evaluate, `document.querySelector("${privacyModal}").classList.contains("is-active")`, "privacy modal");
    docs.privacyHtml = await dom.exportDoc(privacyModal, "#privacy_notrack_txtarea", "HTML");
    docs.privacyMd = await dom.exportDoc(privacyModal, "#privacy_notrack_txtarea", "Markdown");
    await dom.closeModal(privacyModal);
    log(`privacy policy exported (${docs.privacyHtml.length} html chars, ${docs.privacyMd.length} markdown chars)`);

    await dom.openDocCard("Terms & Conditions");
    const termsModal = "#modal-terms";
    await waitFor(evaluate, `document.querySelector("${termsModal}").classList.contains("is-active")`, "terms modal");
    docs.termsHtml = await dom.exportDoc(termsModal, "#tandc_txtarea", "HTML");
    docs.termsMd = await dom.exportDoc(termsModal, "#tandc_txtarea", "Markdown");
    await dom.closeModal(termsModal);
    log(`terms exported (${docs.termsHtml.length} html chars, ${docs.termsMd.length} markdown chars)`);

    return { docs };
  } finally {
    await session.close();
  }
}

// ---------------------------------------------------------------------------
// Merge generator output with Vela TV addenda + write web / in-app copies
// ---------------------------------------------------------------------------
function escapeHtml(text) {
  return text
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function inlineMdToHtml(text) {
  let out = escapeHtml(text);
  out = out.replace(/`([^`]+)`/g, "<code>$1</code>");
  out = out.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
  out = out.replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, '<a href="$2">$1</a>');
  return out;
}

/** Converts the small Markdown subset used by the addenda to HTML. */
function mdToHtml(markdown) {
  const lines = markdown.replace(/\r\n/g, "\n").split("\n");
  const html = [];
  let listOpen = false;
  const closeList = () => {
    if (listOpen) {
      html.push("</ul>");
      listOpen = false;
    }
  };
  for (const raw of lines) {
    const line = raw.trimEnd();
    if (!line.trim()) {
      closeList();
      continue;
    }
    const heading = /^(#{1,3})\s+(.*)$/.exec(line);
    if (heading) {
      closeList();
      const level = heading[1].length + 1; // page content starts at <h2> (h1 is the page title)
      html.push(`<h${level}>${inlineMdToHtml(heading[2])}</h${level}>`);
      continue;
    }
    const bullet = /^-\s+(.*)$/.exec(line.trim());
    if (bullet) {
      if (!listOpen) {
        html.push("<ul>");
        listOpen = true;
      }
      html.push(`<li>${inlineMdToHtml(bullet[1])}</li>`);
      continue;
    }
    closeList();
    html.push(`<p>${inlineMdToHtml(line.trim())}</p>`);
  }
  closeList();
  return html.join("\n");
}

const PAGE_STYLE = `
    :root { color-scheme: light; }
    * { box-sizing: border-box; }
    body {
      margin: 0 auto; padding: 2.5rem 1.25rem 3.5rem; max-width: 820px;
      font-family: "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
      font-size: 16px; line-height: 1.65; color: #1f2937; background: #ffffff;
    }
    header.vela-header { display: flex; align-items: center; gap: 0.75rem; margin-bottom: 1.75rem; padding-bottom: 1rem; border-bottom: 2px solid #3b82f6; }
    header.vela-header .vela-mark { width: 34px; height: 34px; flex: none; }
    header.vela-header .vela-name { font-size: 1.15rem; font-weight: 700; color: #0b1020; letter-spacing: 0.01em; }
    header.vela-header nav { margin-left: auto; display: flex; gap: 1rem; font-size: 0.9rem; }
    a { color: #1d4ed8; }
    strong { color: #0b1020; }
    h1 { font-size: 1.9rem; line-height: 1.25; color: #0b1020; margin: 2.25rem 0 0.75rem; }
    h2 { font-size: 1.4rem; line-height: 1.3; color: #0b1020; margin: 2rem 0 0.6rem; }
    h3 { font-size: 1.12rem; color: #0b1020; margin: 1.5rem 0 0.4rem; }
    p { margin: 0.6rem 0; }
    ul { margin: 0.6rem 0 0.9rem; padding-left: 1.4rem; }
    li { margin: 0.35rem 0; }
    code { font-family: Consolas, "SFMono-Regular", Menlo, monospace; font-size: 0.92em; background: #f1f5f9; padding: 0.1em 0.35em; border-radius: 4px; }
    hr { border: none; border-top: 1px solid #e2e8f0; margin: 2.5rem 0 1.25rem; }
    footer.vela-footer { margin-top: 2.5rem; padding-top: 1rem; border-top: 1px solid #e2e8f0; font-size: 0.88rem; color: #6b7280; }
    @media (max-width: 560px) { body { padding: 1.5rem 1rem 2.5rem; } header.vela-header nav { display: none; } }
    @media print { body { max-width: none; padding: 0; } header.vela-header nav { display: none; } }
`;

const VELA_MARK_SVG = `<svg class="vela-mark" viewBox="0 0 108 108" aria-hidden="true"><rect width="108" height="108" rx="22" fill="#0B1020"/><rect x="22" y="30" width="64" height="48" rx="6" fill="#3B82F6"/><rect x="30" y="40" width="44" height="28" rx="4" fill="#0B1020"/><path d="M48 46l16 8-16 8z" fill="#FFFFFF"/></svg>`;

function velaHeader(current) {
  const links = ['<a href="../index.html">Home</a>'];
  if (current !== "privacy") links.push('<a href="./privacy-policy.html">Privacy Policy</a>');
  if (current !== "terms") links.push('<a href="./terms-and-conditions.html">Terms &amp; Conditions</a>');
  links.push('<a href="../log.html">Release log</a>');
  links.push('<a href="https://github.com/amazonpraji/vela-tv">GitHub</a>');
  return `<header class="vela-header">${VELA_MARK_SVG}<span class="vela-name">Vela TV</span><nav>${links.join("")}</nav></header>`;
}

function insertMarkdownBeforeAttribution(generatedMd, addendumMd) {
  const lines = generatedMd.replace(/\r\n/g, "\n").split("\n");
  let index = lines.findIndex((line) => /was generated by/i.test(line));
  if (index === -1) index = lines.length;
  else if (index > 0 && /^(-{3,}|\*{3,})\s*$/.test(lines[index - 1])) index -= 1;
  const merged = [...lines.slice(0, index), addendumMd.trim(), "", ...lines.slice(index)];
  return merged.join("\n").replace(/\n{3,}/g, "\n\n").trimEnd() + "\n";
}

function mergeHtml(generatedHtml, addendumHtml, current) {
  const html = generatedHtml.replace(/\r\n/g, "\n");
  const withAddendum = /<hr\s*\/?>/i.test(html)
    ? html.replace(/<hr\s*\/?>/i, `${addendumHtml}\n<hr>`)
    : html.replace(/<\/body>/i, `${addendumHtml}\n</body>`);
  const styled = withAddendum.replace(
    /<style>[\s\S]*?<\/style>/i,
    `<style>${PAGE_STYLE}</style>`,
  );
  return styled
    .replace(/(<body[^>]*>)/i, `$1\n${velaHeader(current)}`)
    .replace(
      /<\/body>/i,
      `<footer class="vela-footer">Vela TV is free and ad-free. This document is also available inside the Vela TV app under Legal.</footer>\n</body>`,
    );
}

function renderAddendum(markdown) {
  return markdown
    .replaceAll("{{effectiveDate}}", config.effectiveDate)
    .replaceAll("{{contactEmail}}", config.contactEmail)
    .replaceAll("{{developerName}}", config.developerName);
}

function landingPage() {
  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Vela TV - Legal</title>
  <style>${PAGE_STYLE}
    .vela-cards { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); margin-top: 2rem; }
    .vela-card { display: block; text-decoration: none; padding: 1.25rem 1.35rem; border: 1px solid #dbe3ef; border-radius: 14px; color: inherit; background: #f8fafc; }
    .vela-card:hover { border-color: #3b82f6; background: #eff6ff; }
    .vela-card strong { display: block; font-size: 1.12rem; margin-bottom: 0.3rem; }
    .vela-card span { color: #4b5563; font-size: 0.95rem; }
    .vela-lead { font-size: 1.05rem; color: #374151; }
  </style>
</head>
<body>
${velaHeader("index")}
<h1>Vela TV - Legal</h1>
<p class="vela-lead">Vela TV is a free, ad-free IPTV player for Android TV and Android phones. It ships no channels or playlists, has no accounts, no advertising and no analytics, and keeps your playlists and viewing preferences on your device.</p>
<div class="vela-cards">
  <a class="vela-card" href="./privacy-policy.html"><strong>Privacy Policy</strong><span>What the app stores on your device, which network connections it makes, and the permissions it requests.</span></a>
  <a class="vela-card" href="./terms-and-conditions.html"><strong>Terms &amp; Conditions</strong><span>The terms that apply when you use Vela TV, including your responsibility for the sources you add.</span></a>
  <a class="vela-card" href="../log.html"><strong>Release log</strong><span>Every Vela TV version, what changed in it and when it was released.</span></a>
  <a class="vela-card" href="https://github.com/amazonpraji/vela-tv"><strong>Source code</strong><span>Vela TV is built in the open on GitHub with Kotlin, Jetpack Compose and Media3.</span></a>
</div>
<footer class="vela-footer">Effective ${escapeHtml(config.effectiveDate)}. Contact: <a href="mailto:${escapeHtml(config.contactEmail)}">${escapeHtml(config.contactEmail)}</a>.</footer>
</body>
</html>
`;
}

async function main() {
  const server = await startStaticServer();
  const baseUrl = `http://127.0.0.1:${server.address().port}/`;
  let docs;
  try {
    ({ docs } = await runWizard(baseUrl));
  } finally {
    server.close();
    server.closeAllConnections?.();
  }

  const privacyAddendum = renderAddendum(await readFile(path.join(HERE, "privacy-addendum.md"), "utf8"));
  const termsAddendum = renderAddendum(await readFile(path.join(HERE, "terms-addendum.md"), "utf8"));

  const privacyMd = insertMarkdownBeforeAttribution(docs.privacyMd, privacyAddendum);
  const termsMd = insertMarkdownBeforeAttribution(docs.termsMd, termsAddendum);
  const privacyHtml = mergeHtml(docs.privacyHtml, mdToHtml(privacyAddendum), "privacy");
  const termsHtml = mergeHtml(docs.termsHtml, mdToHtml(termsAddendum), "terms");

  const legalWebDir = path.join(ROOT, "docs", "legal");
  const legalAppDir = path.join(ROOT, "app", "src", "main", "assets", "legal");
  await mkdir(legalWebDir, { recursive: true });
  await mkdir(legalAppDir, { recursive: true });

  await writeFile(path.join(legalWebDir, "privacy-policy.html"), privacyHtml, "utf8");
  await writeFile(path.join(legalWebDir, "terms-and-conditions.html"), termsHtml, "utf8");
  await writeFile(path.join(legalWebDir, "privacy-policy.md"), privacyMd, "utf8");
  await writeFile(path.join(legalWebDir, "terms-and-conditions.md"), termsMd, "utf8");
  await writeFile(path.join(legalWebDir, "index.html"), landingPage(), "utf8");
  await writeFile(path.join(ROOT, "docs", ".nojekyll"), "", "utf8");
  await writeFile(path.join(legalAppDir, "privacy-policy.md"), privacyMd, "utf8");
  await writeFile(path.join(legalAppDir, "terms-and-conditions.md"), termsMd, "utf8");

  console.log("Generated:");
  for (const file of [
    "docs/legal/index.html",
    "docs/legal/privacy-policy.html",
    "docs/legal/terms-and-conditions.html",
    "docs/legal/privacy-policy.md",
    "docs/legal/terms-and-conditions.md",
    "app/src/main/assets/legal/privacy-policy.md",
    "app/src/main/assets/legal/terms-and-conditions.md",
  ]) {
    console.log(`  ${file}`);
  }
}

main().catch((error) => {
  console.error(error.stack || String(error));
  process.exit(1);
});
