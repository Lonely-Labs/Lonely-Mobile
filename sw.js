const CACHE_NAME = 'lonelyexe-v2.1';
const VERSION = '2.1.0';

const ASSETS_TO_CACHE = [
  '/LO/',
  '/LO/index.html'
];

self.addEventListener('install', (event) => {
  console.log('[PWA] Instalando versão:', VERSION);
  self.skipWaiting();
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => {
        console.log('[PWA] Cache aberto');
        return cache.addAll(ASSETS_TO_CACHE);
      })
      .catch(err => console.log('[PWA] Erro no cache:', err))
  );
});

self.addEventListener('activate', (event) => {
  console.log('[PWA] Ativando...');
  event.waitUntil(
    caches.keys().then((cacheNames) => {
      return Promise.all(
        cacheNames.filter((name) => name !== CACHE_NAME)
          .map((name) => {
            console.log('[PWA] Apagando cache antigo:', name);
            return caches.delete(name);
          })
      );
    }).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const request = event.request;
  
  if (request.method !== 'GET') return;
  
  event.respondWith(
    fetch(request)
      .then((networkResponse) => {
        caches.open(CACHE_NAME).then((cache) => {
          cache.put(request, networkResponse.clone());
        });
        return networkResponse;
      })
      .catch(() => {
        return caches.match(request).then((cachedResponse) => {
          if (cachedResponse) return cachedResponse;
          return new Response('Você está sem internet. Verifique sua conexão.');
        });
      })
  );
});
