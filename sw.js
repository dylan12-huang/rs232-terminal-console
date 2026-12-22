// [V4.2 2026-11-23] 改名讓已安裝的 PWA 丟掉舊快取、抓新版的 HTML（這個 Service Worker 是快取優先，不改名會一直用舊檔）
// [2026-12-22 dylan12] 選擇頁加了 Android 下載入口，再改名一次讓舊訪客看得到
const CACHE_NAME = 'rs232-v4.2.1';
const ASSETS_TO_CACHE = [
    './index.html',
    './RS232Terminal.html',
    './RS232Terminal(Style 2).html',
    './manifest.json',
    './manifest-style2.json',
    './icon-192.png',
    './icon-512.png',
    './sw.js'
];

self.addEventListener('install', (event) => {
    event.waitUntil(
        caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS_TO_CACHE))
    );
    self.skipWaiting();
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys().then((cacheNames) => {
            return Promise.all(
                cacheNames.map((cache) => {
                    if (cache !== CACHE_NAME) return caches.delete(cache);
                })
            );
        })
    );
    self.clients.claim();
});

self.addEventListener('fetch', (event) => {
    event.respondWith(
        caches.match(event.request).then((cachedResponse) => {
            if (cachedResponse) return cachedResponse;

            return fetch(event.request).then((networkResponse) => {
                if (event.request.url.includes('fonts.googleapis.com') ||
                    event.request.url.includes('fonts.gstatic.com')) {
                    const resClone = networkResponse.clone();
                    caches.open(CACHE_NAME).then(cache => cache.put(event.request, resClone));
                }
                return networkResponse;
            }).catch(() => {
                console.warn('Network offline and asset not in cache:', event.request.url);
            });
        })
    );
});
