const scope = new URL(self.registration.scope);
const cachePrefix = `molecule-catalog-shell:${scope.pathname}:`;
const cacheName = `${cachePrefix}v1`;
const indexUrl = new URL("index.html", scope).href;
const composeResources = "composeResources/kotlinproject.shared.generated.resources/";
const bundledResources = [
    "values/strings.commonMain.cvr",
    "values-en/strings.commonMain.cvr",
    "drawable/favorite_star.xml",
    "drawable/favorite_star_outline.xml",
    "drawable/theme_moon.xml",
    "drawable/theme_sun.xml",
    "files/chembl-response-worker.js",
];

self.addEventListener("install", (event) => {
    event.waitUntil(installShell());
});

self.addEventListener("activate", (event) => {
    event.waitUntil(activateShell());
});

async function installShell() {
    const cache = await caches.open(cacheName);
    await cache.addAll([indexUrl, new URL("styles.css", scope).href]);
    await Promise.allSettled(bundledResources.map((path) => cache.add(new URL(composeResources + path, scope).href)));
    await self.skipWaiting();
}

async function activateShell() {
    const names = await caches.keys();
    await Promise.all(names.filter((name) => name.startsWith(cachePrefix) && name !== cacheName)
        .map((name) => caches.delete(name)));
    await self.clients.claim();
}

self.addEventListener("fetch", (event) => {
    const request = event.request;
    const url = new URL(request.url);
    if (request.method !== "GET" || url.origin !== scope.origin || !url.pathname.startsWith(scope.pathname)) return;

    const path = url.pathname.slice(scope.pathname.length);
    if (request.mode === "navigate" && (path === "" || path === "index.html")) {
        respondFromNetwork(event, indexUrl, true);
    } else if (isBundledAsset(path)) {
        respondFromNetwork(event, request, false);
    }
});

function isBundledAsset(path) {
    if (path.startsWith(composeResources)) return true;

    return !path.includes("/") && path !== "service-worker.js" && !path.includes(".hot-update.") &&
        /\.(css|js|mjs|wasm|woff2?)$/.test(path);
}

function respondFromNetwork(event, key, isDocument) {
    const network = fetch(event.request);
    const cachedResponse = () => caches.open(cacheName).then((cache) => cache.match(key)).catch(() => undefined);

    event.waitUntil(network.then((response) => {
        const isHtml = (response.headers.get("content-type") || "").includes("text/html");
        if (response.ok && isHtml === isDocument) {
            const copy = response.clone();
            return caches.open(cacheName).then((cache) => cache.put(key, copy));
        }
    }).catch(() => {}));

    event.respondWith(network.then(
        async (response) => response.status >= 500 ? (await cachedResponse()) || response : response,
        async (error) => {
            const cached = await cachedResponse();
            if (cached) return cached;
            throw error;
        },
    ));
}
