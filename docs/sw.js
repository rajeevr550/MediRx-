/* MediRx Pro Offline-First Service Worker */
const APP_SHELL_CACHE = 'medirx-shell-v2';
const RUNTIME_CDN_CACHE = 'medirx-cdn-v2';

const CORE_SHELL_URLS = [
  './',
  './index.html',
  './favicon.svg',
  './manifest.webmanifest'
];

const BEST_EFFORT_CDN_URLS = [
  'https://cdn.tailwindcss.com',
  'https://unpkg.com/lucide@latest',
  'https://cdnjs.cloudflare.com/ajax/libs/qrcode-generator/1.4.4/qrcode.min.js',
  'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js',
  'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js',
  'https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@500;600;700&family=Noto+Sans+Devanagari:wght@400;600;700&family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Source+Serif+4:wght@600;700&display=swap',
  'https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js',
  'https://www.gstatic.com/firebasejs/11.10.0/firebase-auth.js',
  'https://www.gstatic.com/firebasejs/11.10.0/firebase-firestore.js'
];

const BYPASS_HOSTS = [
  'firestore.googleapis.com',
  'identitytoolkit.googleapis.com',
  'securetoken.googleapis.com',
  'firebaseinstallations.googleapis.com',
  'accounts.google.com',
  'apis.google.com',
  'generativelanguage.googleapis.com',
  'firebasevertexai.googleapis.com',
  'oauth2.googleapis.com'
];

const CACHEABLE_CDN_HOSTS = [
  'cdn.tailwindcss.com',
  'unpkg.com',
  'cdnjs.cloudflare.com',
  'cdn.jsdelivr.net',
  'www.gstatic.com',
  'fonts.googleapis.com',
  'fonts.gstatic.com'
];

self.addEventListener('install', (event) => {
  event.waitUntil((async () => {
    const shellCache = await caches.open(APP_SHELL_CACHE);
    await Promise.allSettled(
      CORE_SHELL_URLS.map(async (url) => {
        try {
          const req = new Request(url, { cache: 'reload' });
          const res = await fetch(req);
          if (res && (res.ok || res.type === 'opaque')) {
            await shellCache.put(url, res.clone());
          }
        } catch (_) {}
      })
    );

    const cdnCache = await caches.open(RUNTIME_CDN_CACHE);
    await Promise.allSettled(
      BEST_EFFORT_CDN_URLS.map(async (url) => {
        try {
          const res = await fetch(url, { mode: 'cors', credentials: 'omit' }).catch(() => fetch(url, { mode: 'no-cors' }));
          if (res && (res.ok || res.type === 'opaque')) {
            await cdnCache.put(url, res.clone());
          }
        } catch (_) {}
      })
    );
  })());
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(
      keys.map((key) => {
        if (key !== APP_SHELL_CACHE && key !== RUNTIME_CDN_CACHE && !key.startsWith('medirx-sub-vault')) {
          return caches.delete(key);
        }
        return Promise.resolve();
      })
    );
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (!req || req.method !== 'GET') return;

  let url;
  try {
    url = new URL(req.url);
  } catch (_) {
    return;
  }

  if (url.protocol !== 'http:' && url.protocol !== 'https:') return;
  if (BYPASS_HOSTS.some((h) => url.hostname === h || url.hostname.endsWith('.' + h))) return;
  if (url.pathname.startsWith('/__/')) return;

  // Navigation requests (HTML pages): Network-first with fast offline cache fallback
  if (req.mode === 'navigate') {
    event.respondWith((async () => {
      const cache = await caches.open(APP_SHELL_CACHE);
      try {
        const netRes = await fetch(req);
        if (netRes && netRes.ok) {
          cache.put('./index.html', netRes.clone()).catch(() => {});
          cache.put(req, netRes.clone()).catch(() => {});
        }
        return netRes;
      } catch (_) {
        const cachedExact = await cache.match(req, { ignoreSearch: true });
        if (cachedExact) return cachedExact;
        const cachedIndex = await cache.match('./index.html') || await cache.match('./');
        if (cachedIndex) return cachedIndex;
        return new Response('MediRx Pro is offline. Please open once with internet to cache the app.', {
          status: 503,
          headers: { 'Content-Type': 'text/plain; charset=utf-8' }
        });
      }
    })());
    return;
  }

  // Same-origin static assets (favicon, manifest, html)
  if (url.origin === self.location.origin) {
    event.respondWith((async () => {
      const cache = await caches.open(APP_SHELL_CACHE);
      const cached = await cache.match(req, { ignoreSearch: true });
      const fetchPromise = fetch(req).then((netRes) => {
        if (netRes && netRes.ok) {
          cache.put(req, netRes.clone()).catch(() => {});
        }
        return netRes;
      }).catch(() => null);
      if (cached) {
        event.waitUntil(fetchPromise);
        return cached;
      }
      const netRes = await fetchPromise;
      return netRes || new Response('', { status: 504 });
    })());
    return;
  }

  // External CDN assets (Tailwind, Lucide, Fonts, Firebase JS SDK, PDF.js, QR, Tesseract)
  if (CACHEABLE_CDN_HOSTS.some((h) => url.hostname === h || url.hostname.endsWith('.' + h))) {
    event.respondWith((async () => {
      const cache = await caches.open(RUNTIME_CDN_CACHE);
      const cached = await cache.match(req);
      const networkFetch = fetch(req).then((netRes) => {
        if (netRes && (netRes.ok || netRes.type === 'opaque')) {
          cache.put(req, netRes.clone()).catch(() => {});
        }
        return netRes;
      }).catch(() => null);
      if (cached) {
        event.waitUntil(networkFetch);
        return cached;
      }
      const netRes = await networkFetch;
      if (netRes) return netRes;
      return new Response('', { status: 504 });
    })());
  }
});

self.addEventListener('sync', (event) => {
  if (event.tag === 'medirx-offline-sync') {
    event.waitUntil((async () => {
      const clientList = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
      clientList.forEach((client) => {
        try {
          client.postMessage({ type: 'MEDIRX_TRIGGER_SYNC' });
        } catch (_) {}
      });
    })());
  }
});

self.addEventListener('message', (event) => {
  if (event.data && event.data.type === 'SKIP_WAITING') {
    self.skipWaiting();
  }
});
