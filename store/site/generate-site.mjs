#!/usr/bin/env node
// Generates the Vela TV GitHub Pages landing page and release log:
//   - docs/index.html   landing page
//   - docs/log.html     release log, rendered from CHANGELOG.md
//   - docs/assets/app-icon.png, docs/assets/feature-graphic.png (copied from store/graphics/)
//
// Usage:
//   node store/site/generate-site.mjs
//
// To add a release, add a `## [x.y.z] - YYYY-MM-DD` section at the top of CHANGELOG.md
// (with optional `### Section` headings and `- bullet` items) and run this script again.
// The generated pages are static HTML with no external requests or scripts.

import { readFile, writeFile, mkdir, copyFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, "..", "..");
const DOCS = path.join(ROOT, "docs");
const REPO_URL = "https://github.com/amazonpraji/vela-tv";
const SITE_URL = "https://amazonpraji.github.io/vela-tv/";

const config = JSON.parse(
  await readFile(path.join(ROOT, "store", "legal", "config.json"), "utf8"),
);
const changelog = await readFile(path.join(ROOT, "CHANGELOG.md"), "utf8");

const PAGE_STYLE = `
    :root { color-scheme: light; }
    * { box-sizing: border-box; }
    body {
      margin: 0 auto; padding: 2.5rem 1.25rem 3.5rem; max-width: 860px;
      font-family: "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
      font-size: 16px; line-height: 1.65; color: #1f2937; background: #ffffff;
    }
    header.vela-header { display: flex; align-items: center; gap: 0.75rem; margin-bottom: 1.75rem; padding-bottom: 1rem; border-bottom: 2px solid #3b82f6; }
    header.vela-header .vela-mark { width: 34px; height: 34px; flex: none; }
    header.vela-header .vela-name { font-size: 1.15rem; font-weight: 700; color: #0b1020; letter-spacing: 0.01em; }
    header.vela-header nav { margin-left: auto; display: flex; flex-wrap: wrap; gap: 1rem; font-size: 0.9rem; }
    a { color: #1d4ed8; }
    strong { color: #0b1020; }
    h1 { font-size: 1.9rem; line-height: 1.25; color: #0b1020; margin: 2rem 0 0.75rem; }
    h2 { font-size: 1.4rem; line-height: 1.3; color: #0b1020; margin: 2rem 0 0.6rem; }
    h3 { font-size: 1.12rem; color: #0b1020; margin: 1.4rem 0 0.4rem; }
    p { margin: 0.6rem 0; }
    ul { margin: 0.6rem 0 0.9rem; padding-left: 1.4rem; }
    li { margin: 0.35rem 0; }
    code { font-family: Consolas, "SFMono-Regular", Menlo, monospace; font-size: 0.92em; background: #f1f5f9; padding: 0.1em 0.35em; border-radius: 4px; }
    footer.vela-footer { margin-top: 2.5rem; padding-top: 1rem; border-top: 1px solid #e2e8f0; font-size: 0.88rem; color: #6b7280; }
    .hero { display: flex; align-items: center; gap: 1.35rem; margin-top: 0.5rem; }
    .hero h1 { margin: 0; }
    .hero-icon { width: 96px; height: 96px; border-radius: 22px; flex: none; box-shadow: 0 6px 18px rgba(11, 16, 32, 0.18); }
    .tagline { font-size: 1.12rem; color: #374151; margin: 0.35rem 0 0.5rem; }
    .meta { color: #6b7280; font-size: 0.92rem; margin: 0.35rem 0 0; }
    .lead { font-size: 1.05rem; color: #374151; }
    .feature { display: block; width: 100%; height: auto; border-radius: 16px; margin: 1.75rem 0 1.5rem; border: 1px solid #e2e8f0; }
    .vela-cards { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); margin: 1.75rem 0 0.5rem; }
    .vela-card { display: block; text-decoration: none; padding: 1.2rem 1.3rem; border: 1px solid #dbe3ef; border-radius: 14px; color: inherit; background: #f8fafc; }
    .vela-card:hover { border-color: #3b82f6; background: #eff6ff; }
    .vela-card strong { display: block; font-size: 1.08rem; margin-bottom: 0.3rem; }
    .vela-card span { color: #4b5563; font-size: 0.95rem; }
    .release { border-top: 1px solid #e2e8f0; padding-top: 1.6rem; margin-top: 1.6rem; }
    .release:first-of-type { border-top: none; padding-top: 0.25rem; margin-top: 0.75rem; }
    .release-head { display: flex; flex-wrap: wrap; align-items: baseline; gap: 0.65rem; }
    .release-head h2 { margin: 0; font-size: 1.5rem; }
    .release-head time { color: #6b7280; font-size: 0.92rem; }
    .release-badge { display: inline-block; padding: 0.1rem 0.55rem; border-radius: 999px; background: #dbeafe; color: #1d4ed8; font-size: 0.78rem; font-weight: 700; letter-spacing: 0.02em; text-transform: uppercase; }
    .release-lead { font-size: 1.02rem; color: #374151; margin: 0.6rem 0 0.25rem; }
    .note { color: #4b5563; font-size: 0.92rem; }
    @media (max-width: 620px) {
      body { padding: 1.5rem 1rem 2.5rem; }
      header.vela-header nav { display: none; }
      .hero { align-items: flex-start; }
      .hero-icon { width: 72px; height: 72px; border-radius: 17px; }
    }
`;

const VELA_MARK_SVG = `<svg class="vela-mark" viewBox="0 0 108 108" aria-hidden="true"><rect width="108" height="108" rx="22" fill="#0B1020"/><rect x="22" y="30" width="64" height="48" rx="6" fill="#3B82F6"/><rect x="30" y="40" width="44" height="28" rx="4" fill="#0B1020"/><path d="M48 46l16 8-16 8z" fill="#FFFFFF"/></svg>`;

function escapeHtml(text) {
  return String(text)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

// Supports `code`, **bold** and [links](url) inside CHANGELOG lines.
function inlineMd(text) {
  return escapeHtml(text)
    .replace(/`([^`]+)`/g, "<code>$1</code>")
    .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2">$1</a>');
}

function siteHeader(current) {
  const links = [
    ["home", "./index.html", "Home"],
    ["log", "./log.html", "Release log"],
    ["privacy", "./legal/privacy-policy.html", "Privacy Policy"],
    ["terms", "./legal/terms-and-conditions.html", "Terms &amp; Conditions"],
    ["source", REPO_URL, "GitHub"],
  ]
    .filter(([id]) => id !== current)
    .map(([, href, label]) => `<a href="${href}">${label}</a>`)
    .join("");
  return `<header class="vela-header">${VELA_MARK_SVG}<span class="vela-name">Vela TV</span><nav>${links}</nav></header>`;
}

function parseChangelog(markdown) {
  const releases = [];
  let release = null;
  let section = null;
  let item = null;
  for (const raw of markdown.replace(/\r\n/g, "\n").split("\n")) {
    const line = raw.trimEnd();
    const heading = /^##\s+\[([^\]]+)\]\s+-\s+(\d{4}-\d{2}-\d{2})\s*$/.exec(line);
    if (heading) {
      release = { version: heading[1], date: heading[2], lead: [], sections: [] };
      releases.push(release);
      section = null;
      item = null;
      continue;
    }
    if (!release) continue; // file intro and "Unreleased" notes are not rendered
    const sub = /^###\s+(.+)$/.exec(line);
    if (sub) {
      section = { title: sub[1].trim(), items: [] };
      release.sections.push(section);
      item = null;
      continue;
    }
    if (!line.trim()) {
      item = null;
      continue;
    }
    const bullet = /^-\s+(.*)$/.exec(line);
    if (bullet) {
      if (!section) {
        section = { title: "", items: [] };
        release.sections.push(section);
      }
      item = { text: bullet[1].trim() };
      section.items.push(item);
      continue;
    }
    if (item) {
      item.text += " " + line.trim();
    } else if (!section) {
      release.lead.push(line.trim());
    } else {
      item = { text: line.trim() };
      section.items.push(item);
    }
  }
  return releases;
}

function formatDate(iso) {
  const [year, month, day] = iso.split("-").map(Number);
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(Date.UTC(year, month - 1, day)));
}

function footer() {
  return `<footer class="vela-footer">Vela TV is free and ad-free. Published by ${escapeHtml(config.developerName)}. Contact: <a href="mailto:${escapeHtml(config.contactEmail)}">${escapeHtml(config.contactEmail)}</a>.</footer>`;
}

function logPage(releases) {
  const articles = releases
    .map((release, index) => {
      const badge = index === 0 ? '<span class="release-badge">Latest</span>' : "";
      const lead = release.lead.length
        ? `    <p class="release-lead">${inlineMd(release.lead.join(" "))}</p>\n`
        : "";
      const sections = release.sections
        .map((section) =>
          [
            section.title ? `    <h3>${inlineMd(section.title)}</h3>` : null,
            "    <ul>",
            ...section.items.map((item) => `      <li>${inlineMd(item.text)}</li>`),
            "    </ul>",
          ]
            .filter(Boolean)
            .join("\n"),
        )
        .join("\n");
      return `  <article class="release">
    <div class="release-head">
      <h2 id="v${escapeHtml(release.version.replaceAll(".", "-"))}">v${escapeHtml(release.version)}</h2>
      ${badge}
      <time datetime="${escapeHtml(release.date)}">${escapeHtml(formatDate(release.date))}</time>
    </div>
${lead}${sections}
  </article>`;
    })
    .join("\n");

  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Vela TV - Release log</title>
  <meta name="description" content="Release log for Vela TV, a free, ad-free IPTV player for Android TV and Android phones.">
  <link rel="canonical" href="${SITE_URL}log.html">
  <link rel="icon" type="image/png" href="./assets/app-icon.png">
  <style>${PAGE_STYLE}</style>
</head>
<body>
${siteHeader("log")}
<h1>Release log</h1>
<p class="lead">Every Vela TV release, newest first. The same history is kept in <a href="${REPO_URL}/blob/main/CHANGELOG.md">CHANGELOG.md</a> in the source repository.</p>
${articles}
${footer()}
</body>
</html>
`;
}

function indexPage(latest) {
  const versionLine = latest
    ? `Version <strong>${escapeHtml(latest.version)}</strong> &middot; ${escapeHtml(formatDate(latest.date))} &middot; Package <code>dev.velatv.app</code> &middot; Android 7.0+ (API 24+), Android TV and phones`
    : `Package <code>dev.velatv.app</code> &middot; Android 7.0+ (API 24+), Android TV and phones`;
  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Vela TV - Free, ad-free IPTV player for Android TV and phones</title>
  <meta name="description" content="Vela TV is a free, ad-free IPTV player for Android TV and Android phones. Add your own M3U or Xtream playlists; your data stays on your device.">
  <link rel="canonical" href="${SITE_URL}">
  <link rel="icon" type="image/png" href="./assets/app-icon.png">
  <style>${PAGE_STYLE}</style>
</head>
<body>
${siteHeader("home")}
<section class="hero">
  <img class="hero-icon" src="./assets/app-icon.png" alt="Vela TV app icon" width="96" height="96">
  <div>
    <h1>Vela TV</h1>
    <p class="tagline">A free, ad-free IPTV player for Android TV and Android phones.</p>
    <p class="meta">${versionLine}</p>
  </div>
</section>
<img class="feature" src="./assets/feature-graphic.png" alt="Vela TV - free, ad-free IPTV player" width="1024" height="500">
<p class="lead">Vela TV plays the M3U/M3U8 playlists and Xtream Codes accounts you add yourself. It is a player only: it ships no channels or subscriptions, and has no accounts, no advertising, no analytics and no in-app purchases.</p>
<div class="vela-cards">
  <a class="vela-card" href="./log.html"><strong>Release log</strong><span>What changed in every version of Vela TV, newest first.</span></a>
  <a class="vela-card" href="./legal/privacy-policy.html"><strong>Privacy Policy</strong><span>What the app stores on your device, which connections it makes and the permissions it requests.</span></a>
  <a class="vela-card" href="./legal/terms-and-conditions.html"><strong>Terms &amp; Conditions</strong><span>The terms that apply when you use Vela TV, including your responsibility for the sources you add.</span></a>
  <a class="vela-card" href="${REPO_URL}"><strong>Source code</strong><span>Kotlin, Jetpack Compose and Media3 - built in the open on GitHub.</span></a>
</div>
<h2>Highlights</h2>
<ul>
  <li><strong>Free and ad-free</strong> - no advertising, no accounts, no subscriptions and no in-app purchases.</li>
  <li><strong>Private by design</strong> - playlists, Xtream credentials, favourites and recents stay on your device, encrypted with a key held by the Android Keystore; cloud backup is switched off.</li>
  <li><strong>Built for TV and phone</strong> - a remote-friendly TV layout with D-pad focus and a touch-friendly portrait layout for phones, both edge-to-edge.</li>
  <li><strong>Guide, search and zapping</strong> - XMLTV TV guide with a 12-hour on-device cache, favourites, recently watched channels, live search and channel zapping from the remote.</li>
</ul>
${footer()}
</body>
</html>
`;
}

async function main() {
  const releases = parseChangelog(changelog);
  if (!releases.length) {
    throw new Error("No `## [version] - YYYY-MM-DD` sections found in CHANGELOG.md");
  }
  const assetsDir = path.join(DOCS, "assets");
  await mkdir(assetsDir, { recursive: true });
  await copyFile(
    path.join(ROOT, "store", "graphics", "play-icon-512.png"),
    path.join(assetsDir, "app-icon.png"),
  );
  await copyFile(
    path.join(ROOT, "store", "graphics", "feature-graphic-1024x500.png"),
    path.join(assetsDir, "feature-graphic.png"),
  );
  await writeFile(path.join(DOCS, "index.html"), indexPage(releases[0]), "utf8");
  await writeFile(path.join(DOCS, "log.html"), logPage(releases), "utf8");

  console.log("Generated:");
  for (const file of [
    "docs/index.html",
    "docs/log.html",
    "docs/assets/app-icon.png",
    "docs/assets/feature-graphic.png",
  ]) {
    console.log(`  ${file}`);
  }
  console.log(`Releases: ${releases.map((release) => `${release.version} (${release.date})`).join(", ")}`);
}

main().catch((error) => {
  console.error(error.stack || String(error));
  process.exit(1);
});
