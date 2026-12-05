# TOOT FRESH — isolated staging remediation

This branch is isolated from `main`. Do not deploy to the production Cloudflare Pages project or migrate live customer data without separate approval and backups.

## Verified baseline
- Existing Android source README identifies version 2.2.4, with no live device acceptance tests performed.
- Existing iOS source uses local notifications; real background order push still needs APNs/provider and server integration.
- The browser request to `/api/v7/config` returned `{"error":"غير مصرح"}`. This alone does **not** establish what an authenticated app request receives.
- Cloudflare Functions log showed `/api/nearby-config` with runtime outcome `ok`; it did not establish the HTTP status of `/api/v7/config`.

## First fix: config/auth contract
1. Inspect the deployed frontend's `boot()` and API wrapper, then inspect the actual backend handler for `GET /api/v7/config`.
2. Determine whether config is intended to be public, session-authenticated, or authenticated via a separate bootstrap endpoint.
3. If public, return only non-secret flags and public OneSignal App ID; **never** return REST API keys or service secrets.
4. If authenticated, ensure the frontend establishes a valid session before requesting config, with clear unauthorized/retry UI.
5. Test 200/401/403 behavior and response body in staging before changing any production routing.

## Push acceptance
- Android: register subscription on a physical device; send a test push in foreground/background; verify order ownership and status changes.
- iOS: verify Safari PWA install, permission, service worker subscription, and a real remote push on a supported physical iPhone; local notifications do not count as remote push.
- Reject duplicate device registrations and ensure no push is sent to another customer's device.

## Functional regression
- Existing catalog and pricing, order creation, acceptance, countdown, completion, admin printing, and loyalty must remain intact.
- Requested UX: eight compact categories; only one expanded at a time; phone entry before a one-time notification prompt.
- Keep current production database, orders, loyalty records, and credentials untouched until migration is explicitly approved.

## Release gate
No claim of a working APK, iOS remote push, or successful deployment until a build artifact and real-device test evidence exist.
