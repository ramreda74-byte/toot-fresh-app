#!/usr/bin/env node
// Staging-only public API diagnostic. Does not send credentials or modify data.
// Usage: node scripts/check-v7-config.mjs https://YOUR-STAGING-DOMAIN
const base = process.argv[2];
if (!base || !/^https:\/\//i.test(base)) {
  console.error("Usage: node scripts/check-v7-config.mjs https://YOUR-STAGING-DOMAIN");
  process.exit(2);
}
const url = new URL("/api/v7/config", base);
try {
  const response = await fetch(url, {
    method: "GET",
    redirect: "manual",
    headers: { Accept: "application/json" },
    signal: AbortSignal.timeout(12000)
  });
  const raw = await response.text();
  let body;
  try { body = JSON.parse(raw); } catch { body = null; }
  const authDenied = response.status === 401 || response.status === 403 ||
    (body && /غير مصرح|unauthori[sz]ed/i.test(String(body.error || "")));
  console.log(JSON.stringify({
    endpoint: url.origin + url.pathname,
    httpStatus: response.status,
    contentType: response.headers.get("content-type"),
    authDenied: Boolean(authDenied),
    jsonResponse: Boolean(body),
    enabled: body && typeof body.enabled === "boolean" ? body.enabled : null,
    // Never print full config or any secret.
    nextStep: authDenied
      ? "Check the backend auth contract and frontend bootstrap sequence; unauthenticated denial alone does not prove authenticated app failure."
      : response.ok ? "Inspect allowed non-secret config fields and test authenticated app boot on device." : "Inspect backend handler and Cloudflare request logs."
  }, null, 2));
  if (!response.ok || authDenied) process.exitCode = 1;
} catch (error) {
  console.error("Request failed:", error.message);
  process.exitCode = 1;
}
