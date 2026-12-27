/* Native Android transport: only the fixed GET allowlist is routed through Kotlin. */
(() => {
  window.SADI_NATIVE_BRIDGE_BUILD = "2026.12.27-diag3";
  if (!window.SadiRouter) {
    window.SADI_NATIVE_BRIDGE_STATUS = "bridge-unavailable";
    return;
  }
  window.SADI_NATIVE_BRIDGE_STATUS = "bridge-ready";
  const pending = new Map();
  let sequence = 0;
  window.onNativeRouterResponse = (id, status, body, cookiePresent, loginRedirect) => {
    const resolve = pending.get(id);
    if (!resolve) return;
    pending.delete(id);
    if (!status) { resolve(null); return; }
    resolve({ status, body, cookiePresent, loginRedirect });
  };
  const nativeFetch = (url) => new Promise((resolve, reject) => {
    const id = "sadi-" + (++sequence);
    pending.set(id, result => {
      if (!result) { reject(new TypeError("Native router request failed")); return; }
      resolve(new Response(result.body, {
        status: result.status,
        headers: {
          "X-Sadi-Cookie-Present": String(result.cookiePresent),
          "X-Sadi-Login-Redirect": String(result.loginRedirect)
        }
      }));
    });
    try { window.SadiRouter.getLocal(url.pathname + url.search, id); }
    catch (_) { pending.delete(id); reject(new TypeError("Native bridge unavailable")); }
  });
  const originalFetch = window.fetch.bind(window);
  window.fetch = (input, init = {}) => {
    const raw = typeof input === "string" ? input : input.url;
    let url;
    try { url = new URL(raw, window.location.href); } catch (_) { return originalFetch(input, init); }
    if (url.origin === "http://192.168.1.1" && String(init.method || "GET").toUpperCase() === "GET") return nativeFetch(url);
    return originalFetch(input, init);
  };
  window.refreshAfterNativeLogin = () => document.getElementById("refresh-btn")?.click();
})();
