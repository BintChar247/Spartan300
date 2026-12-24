// Keeps the whole app on the phone so it works offline. The deploy workflow replaces the
// version below with the commit, which is what makes installed copies pick up an update.
const CACHE = 'spartan30-__BUILD__';
const FILES = [
  './', 'style.css', 'manifest.webmanifest',
  'js/app.js', 'js/animations.js', 'js/cues.js', 'js/engine.js', 'js/figure.js', 'js/plan.js',
  'js/quick.js', 'js/quotes.js', 'js/store.js', 'js/voice.js', 'js/workout.js',
  'fonts/bebas-neue.woff2', 'fonts/oswald.woff2',
  'icons/icon-180.png', 'icons/icon-192.png', 'icons/icon-512.png',
];

self.addEventListener('install', (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE);
    await cache.addAll(FILES.map((f) => new Request(f, { cache: 'reload' })));
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    for (const key of await caches.keys()) {
      if (key.startsWith('spartan30-') && key !== CACHE) await caches.delete(key);
    }
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    const key = event.request.mode === 'navigate' ? './' : event.request;
    return (await cache.match(key, { ignoreSearch: true })) ?? fetch(event.request);
  })());
});
