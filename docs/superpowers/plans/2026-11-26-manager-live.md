# Manager Live Updates Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Complete manager request workflows and live updates with honest per-device app controls.
**Architecture:** Database-backed family revision + authenticated SSE, reconnect/fallback client, focused manager requests/apps panels on existing dashboard.
**Tech Stack:** React 19, TypeScript, Vinext, D1/SQLite and Supabase SQL adapter, Playwright.
**Spec:** `docs/superpowers/specs/2026-11-26-manager-live-design.md`

## Global Constraints

- Preserve existing dirty work and live database provider; local-only delivery, no publication or enrollment/reset.
- Session/grants/ca apply to every live check. SSE carries revision only.
- No push-while-closed or unsupported OS execution claims.

## Review Focus

- Session revocation, child-specific permissions and midnight shift expiration on a live connection.
- Mutations succeed but revision write fails; client must eventually reconcile without duplicate submission.
- Delayed fetch after logout/family/device switch and refresh queues under frequent events.
- New request from another child must be discoverable without showing unauthorized children.
- Unsupported iOS/Web and essential/protected apps never appear successfully blocked.

### Task 1: Authorized revision and SSE

Files: `lib/server/live.mjs`, `lib/server/service.mjs`, `lib/server/device.mjs`, `tests/manager-live.test.mjs`, PostgreSQL tests.
Interfaces: readManagerRevision(store,req), touchFamilyRevision(store,id), liveResponse(req,{read,interval}), per-request mutation family context.
- [ ] Write failing revision/isolation/revocation/SSE tests, verify RED.
- [ ] Implement minimal live endpoint and success-only mutation notifications; verify SQLite/Postgres tests GREEN.

### Task 2: Reconnect client and requests inbox

Files: `lib/manager-live.mjs`, hook, `components/manager-requests-panel.tsx`, `app/page.tsx`, styles, client unit/browser tests.
Interfaces: startManagerLive({url,refresh,onState,...}) returns stop; request refresh single-flight. Inbox consumes authorized records and per-child permissions.
- [ ] Write failing coalescing/cleanup/reconnect and automatic incoming-request browser tests.
- [ ] Implement live UI state, inbox/badges, retain forms, child web response refresh and scope cancellation; verify tests.

### Task 3: Application controls and guidance

Files: `components/manager-apps-panel.tsx`, `lib/manager.mjs`, `app/guide/page.tsx`, docs, existing policy controls.
- [ ] Add failing tests for per-device capability/platform/essential/busy/search and desired/applied/error labels.
- [ ] Implement app panel and Android/iOS setup guidance with primary-source links; verify block/unblock flow without asserting unsupported execution.

### Task 4: Complete regression and delivery

- [ ] Run backend suite, typecheck/build and manager browser workflows; fix concrete failures.
- [ ] Independent code review, significant fixes + targeted regressions.
- [ ] Package/update manager APK if applicable, verify demo routes/downloads, document real checks and hardware limits; leave changes reviewable.
