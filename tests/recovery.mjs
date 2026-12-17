import { readFileSync } from "node:fs";
import assert from "node:assert/strict";

const read = path => readFileSync(path, "utf8");
const sw = read("sw.js");
const core = JSON.parse(sw.split("workbox.precacheAndRoute(")[1].split(");")[0]);
const optional = JSON.parse(sw.split("const optional = new Set(")[1].split(");")[0]);
assert(!sw.includes("skipWaiting("));
assert(core.some(entry => entry.url === "index.html"));
assert(core.every(({url}) => !url.startsWith("assets/") || url.startsWith("assets/index-")));
assert(core.reduce((bytes, {url}) => bytes + readFileSync(url).length, 0) < 400000);
for (const path of optional) assert(readFileSync(path.slice(1)).length > 0);
const app = read(core.find(({url}) => url.endsWith(".js") && url.startsWith("assets/")).url);
const guard = app.match(/function checkImportSize[^]+?\n}/)[0];
const check = Function("return " + guard)();
for (const limit of [2, 10, 25]) {
  check({size: limit * 1048576}, limit);
  assert.throws(() => check({size: limit * 1048576 + 1}, limit), /Ukuran berkas/);
}
