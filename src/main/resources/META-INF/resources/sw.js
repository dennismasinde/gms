// Minimal service worker. It makes the app installable and leaves every request to the network,
// because the app needs a live connection for payments and check-ins.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));
self.addEventListener('fetch', () => {});
