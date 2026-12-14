const CACHE_NAME = "object-detection-machine-web-v2";
const APP_SHELL = ["/", "/styles.css", "/app.js", "/manifest.webmanifest", "/icon.svg"];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    (async () => {
      const keys = await caches.keys();
      const hadPreviousAppCache = keys.some(
        (key) => key.startsWith("visionguide-web-") && key !== CACHE_NAME
      );
      await Promise.all(
        keys
          .filter((key) => key !== CACHE_NAME)
          .map((key) => caches.delete(key))
      );
      await self.clients.claim();

      // Existing tabs may still display the previous cached HTML document.
      // Reload them once when migrating from an older VisionGuide cache.
      if (hadPreviousAppCache) {
        const windows = await self.clients.matchAll({
          type: "window",
          includeUncontrolled: true
        });
        await Promise.allSettled(
          windows.map((client) => client.navigate(client.url))
        );
      }
    })()
  );
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);

  if (
    request.method !== "GET" ||
    url.origin !== self.location.origin ||
    url.pathname.startsWith("/v1/") ||
    url.pathname === "/health" ||
    url.pathname === "/openapi.json" ||
    url.pathname.startsWith("/docs")
  ) {
    return;
  }

  // Always revalidate page navigations so a previous app shell cannot
  // keep an old visible brand after a deployment. Fall back to cache offline.
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request, { cache: "no-store" })
        .then((response) => {
          if (response.ok && response.type === "basic") {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put("/", copy));
          }
          return response;
        })
        .catch(() => caches.match("/") || Response.error())
    );
    return;
  }

  event.respondWith(
    caches.match(request).then((cached) =>
      cached ||
      fetch(request).then((response) => {
        if (response.ok && response.type === "basic") {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
        }
        return response;
      })
    )
  );
});
