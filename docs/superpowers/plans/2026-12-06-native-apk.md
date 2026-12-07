# Native APK Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Deliver two native APKs with polished Vietnamese UI, real backend flows and strict per-child permissions.
**Architecture:** Keep existing Kotlin child services and backend. Replace manager WebView with native screens, isolated encrypted session storage and HTTP API. Share a small Android UI source set between modules.
**Tech Stack:** Kotlin, Android Views/Canvas, HttpURLConnection, Android Keystore, existing Node API and tests; no new runtime dependencies.
**Spec:** docs/superpowers/specs/2026-12-06-native-apk-design.md (approved by user: “làm luôn, giao diện cực đỉnh cho t”).

## Global Constraints
- Namespace vn.familycare.parent / vn.familycare.child; minSdk 26.
- Native packaged UI; debug backend http://10.0.2.2:5173; release HTTPS configured at build, no server secrets in APK.
- Server enforces per-family/per-child permissions, active schedules and expiration; device credentials remain separate.
- Preserve child service consent, outbox, removal and OS enrollment semantics.
- Real data, truthful stale/offline/permission states, Vietnamese copy, 48dp controls.

## Review Focus
- Revoked grants/401/403: purge old snapshots and deny further actions.
- Family/child switch during request: discard old callbacks.
- Read-only role: cannot mutate policy or use another child's grant.
- Network failure/logout: never carry authenticated state into another account.
- Android permission denial/font scale/insets: keep controls usable and accurately report capability.

### Task 1: Native API and access boundaries
**Files:** parent/.../ManagerAccess.java, ManagerApi.kt, ManagerSession.kt, parent/src/test/.../ManagerAccessTest.java; tests/native-access.test.mjs.
**Interfaces:** ManagerApi.request(path, body?, method): JSONObject; ManagerAccess.can(role, childPermissions, action, childId); ManagerSession manages encrypted cookie and expiry.
- [x] Add behavioral tests for per-child access denial and native cookie auth with device/admin isolation; run to establish missing behavior or existing invariant.
- [x] Implement strict permission utility, encrypted session, HTTP client, debug/release URL configuration.
- [x] Run Java permission checks, backend test suite and Android build baseline.

### Task 2: Shared native visual system
**Files:** android/shared/src/main/java/vn/familycare/ui/CareUi.kt; both build.gradle.kts sourceSets.
**Interfaces:** CareUi text/card/button/input/row/icon/nav/hero helpers and Canvas vector/ring views, accepts Context and colors.
- [x] Create scalable native UI components with vector icons, cards, typed fields, progress ring, bottom navigation and accessible labels.
- [x] Validate Android compilation and inspect emulator rendering at real density.

### Task 3: Native manager flows
**Files:** MainActivity.kt, ManagerScreens.kt, ManagerForms.kt.
**Interfaces:** MainActivity owns generation-guarded requests and bootstrap state; screen/form functions render through shared UI and invoke authorized API actions.
- [x] Implement login/register, family setup, child setup, child/family selection and four primary destinations.
- [x] Add device pairing, quotas/schedules/app controls, command status, stale location, time/removal requests and alerts.
- [x] Add owner-only caregiver invitation/approval/revoke, scoped permission presets and audit view; accept invitation as signed-in intended recipient.
- [x] Verify on emulator with real disposable accounts, including read-only access and logout.

### Task 4: Child redesign and build configuration
**Files:** app/MainActivity.kt, app/ChildPresentation.kt, both manifests/resources/build.gradle.kts.
- [x] Replace visual shell, header, cards, controls and navigation with shared UI; add usage ring and guided pairing with configured backend.
- [x] Preserve all existing sync/actions/permission/removal behavior and revalidate core tests.
- [x] Build/lint both APKs and inspect screens on emulator.

### Task 5: Integration and review
**Files:** scripts/test-native-manager.mjs, docs/native-apk-delivery.md, public/downloads/*.apk.
- [x] Exercise real native auth/family/child/pairing and child requests on dedicated test data; verify endpoint health.
- [x] Run npm test, child core tests, Java access tests, Gradle assemble/lint and UI smoke checks.
- [x] Request independent code review, fix material issues and repeat affected checks.
- [x] Copy verified APKs to downloads, install both, record screenshots and precise limitations. Leave changes reviewable in workspace; do not push or publish.

## Execution ledger
- Ruling: work in existing feature branch feat/supabase-shared-data without creating a worktree; user requested immediate local execution and existing tool caches/emulator use this checkout. Only pre-existing change was the design doc written in this conversation.
- Pre-flight: manager consumes shared UI and API; child consumes shared UI only. Keep backend cookie sessions compatible with existing browser clients.
- Task 1: complete — Java access checks RED (missing class/method) then GREEN (9 assertions); 79 Node tests passed.
- Task 2: complete — shared native UI compiled and visually checked on emulator. Fixed section trailing label measurement after screenshot exposed excessive row height.
- Task 3: complete — native owner and read-only manager integration passed, including real time approval and direct forbidden policy mutation.
- Task 4: complete — child service invariants retained; core 16+31 assertions and live 10 assertions passed, all four navigation destinations verified.
- Task 5: complete — both APKs and lint verified, independent code review findings corrected, hashes recorded during delivery, final APKs copied and installed (versionCode 4).
- Ruling: add standalone real SQLite backend for native development, preserving existing Supabase config — remote initial live test returned 500/large latency; persistent native-local state avoids cloud mutation during emulator testing. Remote disposable data cleaned; online flow remains unverified.
- Review fixes: canonical API Origin/path; session transport cannot persist/clear auth; capture cookie at request launch; generation guard owns session callbacks; expired session purges UI; unsigned ticker preserves typing/auth requests; live child ring refreshes.
- Evidence: outputs/native-final-node-tests.log, native-manager-final.log, native-child-final.log, native-manager-live.log, native-child-live.log, native-release-guard.log; screenshots under outputs/.
- Final state: native backend running hidden on port 5173 with persistent SQLite; both apps installed, manager login opened; no sample account or paired test device retained. Changes remain in current workspace, not pushed or published.
