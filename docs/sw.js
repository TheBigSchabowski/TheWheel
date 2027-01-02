const CACHE_NAME = "thewheel-pwa-v1.2.0";

const PRECACHE_URLS = [
  "./",
  "./index.html",
  "./styles.css",
  "./physics.js",
  "./app.js",
  "./manifest.webmanifest",
  "./assets/icon-192.png",
  "./assets/wheel_card_bg.jpg",
  "./assets/wheel_disc.png",
  "./assets/wheel_pointer.png",
  "./assets/wheel_dark_bg.jpg",
  "./assets/wheel_dark_disc.png",
  "./assets/wheel_dark_pointer.png",
  "./assets/wheel_matchbook_bg.jpg",
  "./assets/wheel_matchbook_disc.png",
  "./assets/wheel_matchbook_pointer.png",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(PRECACHE_URLS))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key !== CACHE_NAME)
          .map((key) => caches.delete(key))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;

  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  event.respondWith(
    caches.match(req).then((cached) => {
      if (cached) return cached;
      return fetch(req)
        .then((response) => {
          if (response && response.status === 200 && response.type === "basic") {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(req, copy));
          }
          return response;
        })
        .catch(() => {
          if (req.mode === "navigate") {
            return caches.match("./index.html");
          }
          return undefined;
        });
    })
  );
});
