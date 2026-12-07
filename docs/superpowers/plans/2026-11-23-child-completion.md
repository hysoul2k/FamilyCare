# Child Android Completion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Deliver a usable native child APK connected to the existing manager backend.
**Architecture:** Preserve Kotlin collectors/Keystore and API, introduce testable Java rules, focused action/location/protection classes and a native four-tab UI.
**Tech Stack:** Kotlin, Android SDK 35/min 26, Java 17, existing Node API tests.
**Spec:** `docs/superpowers/specs/2026-11-23-child-completion-design.md`

## Global Constraints

- No new runtime dependency, fabricated telemetry, hidden sharing or automatic enrollment.
- Preserve pre-existing dirty manager files; work in current feature checkout under user's autonomy instruction.
- Network outside UI thread. Optional permissions remain optional. Backend capability reflects OS state.

## Review Focus

- Revocation or stopped sharing must not leave collectors uploading.
- Lost response must retain request/result IDs and avoid duplicate requests or false success.
- Coarse-only/disabled GPS and denied permissions must remain usable.
- UI recreation/backgrounding must not crash or silently enable sharing.
- Uninstall approval must not be bypassed by unpair or a stale command.

### Task 1: Rules and API alignment

Files: new `ChildRules.java`, `ChildRulesTest.java`; modify `test-core.ps1`, `Telemetry.kt`, `lib/server/device.mjs`; new `tests/child-client.test.mjs`.
Interfaces: URL validation, request validation, retry delay and next hour boundary in ChildRules; API accepts sharingActive boolean and idempotent time retries.
- [x] Write tests for invalid URL, public HTTP, 5/15/30 requests, hour boundaries, retry caps and API retry/consent semantics; run and confirm RED.
- [x] Implement rules and minimal API/collector corrections; run `android/test-core.ps1` and `node --test tests/child-client.test.mjs` and confirm GREEN.

### Task 2: Device functionality and UI

Files: `DeviceApi.kt`, `ChildActions.kt`, `LocationCollector.kt`, `RemovalProtection.kt`, `SyncEngine.kt`, `SyncService.kt`, `MainActivity.kt`, manifest/build config.
Interfaces: ChildActions returns server-confirmed results/history with persisted request IDs; LocationCollector captures fresh permitted locations; RemovalProtection owns OS state; SyncEngine records lastSync/service/errors/release result. UI consumes these without direct network calls.
- [x] Add focused safety regression tests for release/retry/permission rules and run RED.
- [x] Implement SOS/time/removal/location/protection/service lifecycle, four-tab UI and permission/onboarding flows.
- [x] Run safety tests, `:app:assembleDebug :app:lintDebug`; fix errors and verify no new lint errors.

### Task 3: Integration, package and review

Files: new emulator smoke script/test evidence under ignored outputs; `android/README.md`, delivery report, APK download and install page reference if needed.
- [x] Run API suite, Android tests/build/lint and emulator smoke against isolated test family where possible; clean test account/family without touching existing data.
- [x] Request independent code review, correct significant findings with regression tests, repeat affected checks.
- [x] Copy built APK to `public/downloads/family-care-child-debug.apk`, verify hash, document actual results and remaining physical/managed-device checks. Leave repository changes reviewable without committing unrelated work.

