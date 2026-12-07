# Manager completion implementation plan

> Execute inline with executing-plans. User requested autonomous execution (yolo); retain the existing feature checkout and do not publish or change the child implementation.

**Goal:** Deliver a usable manager for web, Android WebView APK and iPhone standalone web app, with a documented pairing boundary for an independently built child app.

**Architecture:** Extend the existing dashboard, API, database adapters and Android parent module. Retain legacy child credentials and API payloads. Device telemetry is supplied by the child implementation; show actual capability/confirmation states.

**Tech stack:** React/TypeScript, Vinext, SQLite/D1/Supabase adapters, Kotlin WebView.

## Global constraints
- Preserve Android child and web child source.
- Support existing 64-character pairing codes; issue 12-character cryptographically random codes, valid once for ten minutes, normalized for manual entry.
- Distinguish owner, parent, teacher, babysitter; retain legacy caregiver invitations.
- Permission decisions stay per child in both UI and API; schedules/expiry/revocation apply on every request.
- No private telemetry in offline caches. No unverified claims of background delivery or OS enforcement.

## Review focus
- Pairing replay, expiry, malformed codes and guessing throttles.
- Multiple children with different delegated permissions.
- Teacher/babysitter attempts to obtain control or administrative access.
- Existing long-code child clients and existing invitations.
- Browser and mobile rendering, real enrollment and navigation after selection changes.

## Task 1: Pairing and delegated roles
- [x] Add failing API tests for readable codes, normalization, single-use/expiry and invalid-attempt throttling; test teacher/babysitter restrictions, scoped bootstrap permissions, child profile edits.
- [x] Implement pairing helpers and service changes without database schema changes.
- [x] Run focused tests then full suite.

## Task 2: Manager experience
- [x] Add tested shared role/permission/navigation helpers with per-child checks.
- [x] Implement pairing panel with server address, expiry, copyable integration payload and connection confirmation.
- [x] Add named roles, understandable permission labels, care-day selection, profile editing and scoped navigation.
- [x] Preserve existing policy, usage, calls, zones, approvals, insights and settings flows; remove dependency on bundled child APK in primary connection flow.

## Task 3: Platform delivery and integration handoff
- [x] Document exact HTTP requests/responses and child developer checklist.
- [x] Add browser acceptance coverage for pairing and role visibility; run suite, typecheck, web build and browser QA.
- [x] Build Android parent APK where JDK/SDK permit; copy successful artifact to public downloads.
- [x] Independent code review, address material findings and report verification limits.

## Execution record
- Baseline: 42/42 npm tests pass. Existing branch feat/supabase-shared-data, clean working tree.
- Working in the requested existing checkout; no merge, push or external deployment.


## Final verification
- `npm test`: 51 passed, 0 failed.
- `npm run test:e2e`: 6 passed, 0 failed. Includes code issued in the manager UI, independent enrollment, teacher invitation/approval/login, permission-aware navigation, correct-device lock, install manifest, removal decisions and the existing family/child/import lifecycle.
- `npm run typecheck`: exit 0.
- `npm run build`: exit 0; includes /guide and /integration.
- Android JDK17/SDK35: `:parent:assembleDebug :parent:lintDebug --offline --console=plain`: BUILD SUCCESSFUL. Copied parent APK to public/downloads; SHA256 302012D182998458527CED00EBD561F03E7BEB3D5891B02F255C45BBBC22BF1B.
- `git diff --check`: clean apart from Git line-ending notices. No modifications under app/child or android/app.
- Browser screenshot: outputs/manager-mobile-connection.png at 390px viewport; no document horizontal overflow. Physical Android/iOS not tested.
- Read-only independent review completed. Fixed both findings with failing-then-passing API regressions: delegated enroller confirmation projection and visible separator normalization.
- Browser tests also exposed retained mobile menu state after logout. Fixed logout state reset and verified the teacher account-switch journey.
- Early browser test attempts failed on modal/background interaction, an exact label selector and the closed mobile navigation; fixed the tests to follow real user interactions. Removed the two interrupted runs' specific QA accounts/families through the application API. Final full browser suite is green.
- Existing feature checkout preserved. No merge, push, external deployment or child source changes. Runtime/platform limits are documented in docs/manager-delivery-2026-11-23.md.
