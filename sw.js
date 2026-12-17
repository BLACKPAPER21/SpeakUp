if(!self.define){let e,s={};const i=(i,n)=>(i=new URL(i+".js",n).href,s[i]||new Promise(s=>{if("document"in self){const e=document.createElement("script");e.src=i,e.onload=s,document.head.appendChild(e)}else e=i,importScripts(i),s()}).then(()=>{let e=s[i];if(!e)throw new Error(`Module ${i} didn’t register its module`);return e}));self.define=(n,r)=>{const o=e||("document"in self?document.currentScript.src:"")||location.href;if(s[o])return;let d={};const l=e=>i(e,o),t={module:{uri:o},exports:d,require:l};s[o]=Promise.all(n.map(e=>t[e]||l(e))).then(e=>(r(...e),d))}}
define(["./workbox-9c191d2f"], function (workbox) {
  "use strict";
  // Let active recordings finish before a new worker takes over.
  workbox.clientsClaim();
  workbox.precacheAndRoute([
    {
      "url": "registerSW.js",
      "revision": "1872c500de691dce40960bb85481de07"
    },
    {
      "url": "index.html",
      "revision": "preconnect-v1"
    },
    {
      "url": "icon-512.png",
      "revision": "61e856f27430164d3b530de2065f799a"
    },
    {
      "url": "icon-192.png",
      "revision": "a9cb57e49e22e764ecdd0731cf2b3bc2"
    },
    {
      "url": "favicon.svg",
      "revision": "461df8ea35997dc84ad42a0bbda68d4e"
    },
    {
      "url": "assets/index-D6Mf2N78.js",
      "revision": "7dc8c61adb692cd906a8899e9a66f2af84e940ec"
    },
    {
      "url": "assets/index-B3nXMibW.css",
      "revision": "local-styles-v1"
    },
    {
      "url": "manifest.webmanifest",
      "revision": "7805b17a46942c01f12839904da57df0"
    }
  ]);
  workbox.cleanupOutdatedCaches();

  const optional = new Set([
    "/assets/lib-5o6kW-Zg.js",
    "/assets/pdf-B1xfQIrB.js",
    "/assets/pdf.worker-DutuyXWt.js",
    "/assets/pdf.worker-PhvoOpM7.mjs",
    "/assets/whisper.worker-DS7Aq0vc.js"
  ]);
  const cacheName = "speakup-tools";
  workbox.registerRoute(
    ({url}) => url.origin === self.location.origin && !url.search && optional.has(url.pathname),
    async ({request, event}) => {
      const cache = await caches.open(cacheName).catch(() => null);
      const hit = await cache?.match(request).catch(() => null);
      if (hit) return hit;
      const response = await fetch(request);
      if (cache && response.status === 200 && !response.redirected &&
          /javascript/i.test(response.headers.get("Content-Type"))) {
        event.waitUntil(cache.put(request, response.clone()).catch(() => {}));
      }
      return response;
    }
  );
  self.addEventListener("activate", event => {
    event.waitUntil((async () => {
      const cache = await caches.open(cacheName);
      for (const request of await cache.keys()) {
        if (!optional.has(new URL(request.url).pathname)) await cache.delete(request);
      }
    })().catch(() => {}));
  });
  workbox.registerRoute(new workbox.NavigationRoute(workbox.createHandlerBoundToURL("index.html")));
});
