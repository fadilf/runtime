// Renders the README mockup screenshots from mockup.html.
// Usage (from the repository root): node tools/screenshots/render.js
// Requires Playwright with Chromium. Output: docs/screenshots/*.png
const path = require("path");
const fs = require("fs");
const { chromium } = require("playwright");

const shots = [
  ["overview", "screen=overview"],
  ["apps", "screen=apps"],
  ["app-detail", "screen=detail"],
  ["session-patterns", "screen=detail&advanced=1&scrollTo=patterns"],
  ["settings", "screen=settings"],
  ["overview-dark", "screen=overview&period=week&theme=dark&scrollTo=week"],
];

(async () => {
  const root = path.resolve(__dirname, "../..");
  const out = path.join(root, "docs/screenshots");
  fs.mkdirSync(out, { recursive: true });
  const page = path.join(__dirname, "mockup.html");
  const browser = await chromium.launch();
  for (const [name, query] of shots) {
    const dark = query.includes("theme=dark");
    const ctx = await browser.newContext({ viewport: { width: 412, height: 915 }, deviceScaleFactor: 2, colorScheme: dark ? "dark" : "light" });
    const tab = await ctx.newPage();
    await tab.goto(`file://${page}?${query}`);
    await tab.evaluate(() => document.fonts.ready);
    await tab.locator("#phone").screenshot({ path: path.join(out, `${name}.png`) });
    await ctx.close();
    console.log(`docs/screenshots/${name}.png`);
  }
  await browser.close();
})();
