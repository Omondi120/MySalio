// MySalio's service worker. Two jobs, and it sends nothing anywhere:
// 1. Keeps a copy of the app's own files, so MySalio opens with no connection once it's on the home screen.
//    The user's records are in the browser's storage, not here; sign-in and sync (/api) are never cached.
// 2. Morning reminders: tapping one opens MySalio, or brings its open tab to the front.
const CACHE = 'mysalio-app-v2'
const SHELL = ['/', '/manifest.webmanifest', '/icon-192.png', '/icon-512.png', '/apple-touch-icon.png',
  '/legal/legal.css', '/legal/privacy.html', '/legal/privacy-sw.html', '/legal/terms.html', '/legal/terms-sw.html', '/legal/licences.html']

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(SHELL)).catch(() => {}).then(() => self.skipWaiting()))
})

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith('mysalio-app-') && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  )
})

const keep = (req, res) => {
  if (res && res.ok && res.type === 'basic') {
    const copy = res.clone()
    caches.open(CACHE).then((c) => c.put(req, copy))
  }
  return res
}

self.addEventListener('fetch', (e) => {
  const req = e.request
  const url = new URL(req.url)
  if (req.method !== 'GET' || url.origin !== self.location.origin || url.pathname.startsWith('/api')) return

  // Pages: the newest when online; offline, the last copy of the app. The privacy policy and terms are pages of their
  // own (below), never kept as the app's page
  if (req.mode === 'navigate' && !url.pathname.startsWith('/legal/')) {
    e.respondWith(
      fetch(req)
        .then((res) => keep('/', res))
        .catch(() => caches.match('/').then((r) => r ?? Response.error())),
    )
    return
  }
  // Built files carry a hash in their name, so a cached one is never stale
  if (url.pathname.startsWith('/assets/')) {
    e.respondWith(caches.match(req).then((hit) => hit ?? fetch(req).then((res) => keep(req, res))))
    return
  }
  // Everything else of ours (icons, fonts, manifest): online first, the copy when offline
  e.respondWith(fetch(req).then((res) => keep(req, res)).catch(() => caches.match(req).then((r) => r ?? Response.error())))
})

self.addEventListener('notificationclick', (e) => {
  e.notification.close()
  e.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((tabs) => {
      const open = tabs.find((t) => new URL(t.url).origin === self.location.origin)
      return open ? open.focus() : self.clients.openWindow('/')
    }),
  )
})
