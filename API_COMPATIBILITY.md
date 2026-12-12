# Web API compatibility audit

Audit basis: the supplied web project's `server/api.ts`, `server/validation.ts`, `src/components/EntryWizard.tsx`, and `src/utils/cloud.ts` snapshot (12 December 2026).

## Route coverage

- The web router registers 77 HTTP endpoints.
- Android declares 76 endpoints in `LedgerApi` and handles `GET /events` separately through `SseEventManager` (77 routes total).
- `POST /auth/father-login` is exposed in `LedgerApi`; Android now provides a Father Mode sign-in dialog and an exit flow that signs out of the stealth session.
- The Android app does not call the unregistered Finance mutation routes (`POST/DELETE /advances`, salary payment writes, loan issue/repayment writes, and rent-payment writes). It uses only the server's implemented read routes and rent-item CRUD.

## Expense-entry contract brought into parity

The current web `EntryWizard` sends these expense payment fields:

- `payVia`: `cash`, `bank`, or `mobile`.
- `bankName`: required for `payVia=bank`.
- `mobileBanking`: required for `payVia=mobile`.
- `method`: `Cash` for cash; selected configured expense method for bank; the selected mobile provider for mobile.

Android now implements the same flow, reads `expense_method`, `mobile_banking`, and `bank` heads, and serializes the corresponding request fields. Salary, salary-advance, and rent entries also have a month-selection step, matching the web wizard.

The Android wizard now reads configured `income_method` heads instead of relying on a hard-coded list. It also allows a one-off typed income sender, matching the web form and server's `personName` contract. Expense categories are sourced only from active `category` heads; hard-coded category choices were removed. The Admin master-data area now exposes the newer `income_category`, `income_method`, `expense_method`, and `mobile_banking` list kinds.

## Employee PATCH behavior

The supplied server code already uses `employeePatchFromRequest()` in `PATCH /employees/:id`, preserving omitted fields. This contradicts the stale warning in the supplied `API.md`. Android uses `EmployeeUpsertRequest` with null fields omitted by the configured Kotlin serialization JSON (`explicitNulls = false`), so omitted profile fields remain omitted on the wire.

## Build and verification status

- The Android Gradle wrapper is present and executable.
- A conventional local Android debug keystore is included for the project's custom `debugConfig` signing setup. It is a debug-only key; do not use it for Play Store/release signing.
- A debug build was attempted in the current execution environment, but Gradle could not download the configured Gradle 9.3.1 distribution because outbound DNS/network access to `services.gradle.org` is unavailable. Therefore no successful APK build or Gradle test result is claimed.
- Release builds still require a real HTTPS `SERVER_BASE_URL` and the project's release signing credentials.

## Rechecking route drift

Run from the Android project root, passing the web project's `server/api.ts` path:

```bash
python tools/verify_api_contract.py ../ledger/server/api.ts
```

The script treats `/events` as covered by `SseEventManager` and compares every other route against Retrofit annotations.

## UI parity and UX hardening (12 December 2026)

API coverage is not the same as complete web UI parity. The supplied web app exposes these primary views: Dashboard, Daily Ledger, Sheet, Rent, Employees, Salary, Loans, and Audit. Android currently exposes Dashboard, Entries, Staff, Finance (Payroll, Staff Loans, Rent), and More, with Admin sections nested under More.

Known UI parity differences from the supplied source snapshot:

- Android has a monthly/custom-range Statement Sheet backed by `GET /transactions/summary`, category drill-down, all-period navigation, streamed XLSX/CSV exports, printable itemized PDF (up to 5,000 rows), and administrator lock/unlock workflows. Browser URL-addressable nested modal history remains web-only.
- Employee profiles expose Overview, cursor-paginated Vouchers (50 rows per page), Salary, Loans/Advances, and Document Vault. Salary/loan/advance details are filtered to the selected employee from backend list endpoints that do not themselves support pagination.
- Audit and activity/security tools are grouped under Android's Admin area rather than exposed as a dedicated primary navigation destination. The audit UI separates Audit chain, Edits & voids, and Period locks.
- Android has XLSX import, backup/restore, and database-wipe controls. Its mobile review dialogs/cards intentionally differ from the web's desktop modal/grid arrangement.

### UX/performance changes in this pass

- Replaced transaction cards with a horizontally scrollable spreadsheet-style ledger. The column header remains visible while records scroll vertically. Columns include date, voucher, type, category/purpose, party, department, payment method, fund source, amount, and status.
- Kept server-side cursor pagination and automatic next-page loading. The table is designed to display every matching record as the user scrolls, without downloading hundreds of thousands of rows at launch. The summary count remains server-reported.
- Employee profile photos can now be tapped to open a larger preview.
- Added a restrained animated pulse to the login brand mark.
- Deferred Dashboard, Transactions, Employees, Finance, and Entry Wizard data requests until their screens are first entered. Previously, their ViewModel initializers started several independent network requests as soon as the main shell was created, even if the user never opened those tabs.
- Simplified the More subtitle and removed a duplicate tagline in About.

### Verification after UX changes

- `tools/verify_api_contract.py ../web/server/api.ts`: passed (77 server routes; 76 Retrofit routes plus SSE).
- Kotlin compiler parser pass over changed source files: no Kotlin parser/`expecting` syntax diagnostics. This is not a complete type-check because AndroidX/Compose/Gradle dependencies are not available to the standalone compiler.
- `./gradlew :app:compileDebugKotlin --offline --no-daemon`: could not start because the wrapper distribution (Gradle 9.3.1) is not cached and outbound network access to `services.gradle.org` is unavailable. A successful Gradle type-check is therefore still pending on a machine with the wrapper distribution and Android dependencies available.


### Additional parity work (12 December 2026)

- Added a dedicated Android Statement Sheet route reachable from More. It uses the web server's period-summary API rather than locally summing a partial page of transactions.
- Added monthly previous/next navigation, opening/income/available/expense/closing balance cards, income and expense category totals, category drill-down into the filtered Transactions screen, all-period-record navigation, and admin-only monthly sign-off/lock.
- Completed the Android Father Mode entry/exit flow using the existing `POST /auth/father-login` API. Successful login updates the authenticated session user; exit signs out of that session. The server remains authoritative for stealth/audit behavior.
- The More screen now includes a concise Statement Sheet shortcut and Father Mode action.

### Current native/web presentation differences (updated 12 December 2026)

- Android uses native Compose navigation rather than reproducing the web app’s URL-addressable nested modal layers.
- Employee profiles expose Overview, paginated Vouchers, Salary, Loans/Advances, and Document Vault tabs. Secondary salary/loan/advance feeds remain constrained by backend unpaginated list endpoints and are filtered on-device.
- The Android workbook importer supports all six import-plan groups, row editing, duplicate actions, employee/loan/fund selectors, payer allocation, guessed-value cues, and server revalidation. Its native mobile review cards/dialogs intentionally replace the desktop spreadsheet grid.
- Audit is under More → Administration and separates Audit chain, Edits & voids, and Period locks. It follows the backend’s existing audit response limit.
- The Compose design uses the same palettes and raised/pressed visual language as the site, but is not intended to be a pixel-for-pixel copy of the responsive web layout.

### Final verification note

- Re-ran the server/Android route contract after the parity additions: 77/77 matched.
- Ran Kotlin parser checks on all changed Kotlin source files: no parser/syntax diagnostics.
- A real Kotlin/Android type-check could not be executed here: the Gradle 9.3.1 wrapper distribution is not cached and the environment cannot resolve `services.gradle.org`. Standalone `kotlinc` has no AndroidX/Compose/Retrofit dependency classpath, so it is not a substitute for Gradle compilation. Do not treat this archive as type-checked or build-verified until `:app:compileDebugKotlin` succeeds in Android Studio or CI.

## Android parity follow-up

- Statement Sheet now calls `GET /transactions/summary` for arbitrary validated date ranges and supports the same quick ranges as the web app (today, yesterday, week, month, last month, year).
- Statement Excel export uses `GET /transactions/export.xlsx?report=statement` and CSV uses `GET /transactions/export.csv`; both preserve server-side streaming rather than collecting all records in Android memory.
- Employee voucher activity uses the transaction cursor API with `employeeId` filtering and 50-row pages. The profile's Load more action advances the server cursor.
- Salary/loan/advance collections continue to use the same list endpoints as the web app and are filtered to the selected employee on-device. The native PDF includes the itemized running-balance ledger up to 5,000 rows; complete large-period transaction detail remains in the streamed XLSX/CSV exports.


### Final statement parity follow-up (12 December 2026)

- Added a native paginated PDF statement. It uses the same server-calculated summary and category totals as the Statement Sheet, includes sign-off metadata when a full-month lock exists, fetches all itemized transactions oldest-first through the server cursor API, and prints debit, credit, and running balance columns. PDF is capped at 5,000 rows for device-memory safety; complete large-period exports remain streamed server-generated XLSX/CSV.
- Added admin-only unlock controls for signed-off months. The Android flow requires an unlock reason and administrator password, calls the existing `POST /locks/:periodKey/unlock` endpoint, clears the local lock state only after server success, and leaves the server’s password confirmation and audit logging authoritative.
- Added explicit password masking in the unlock dialog.
- Verification: API route contract passed (77/77); Kotlin parser pass found no syntax diagnostics in the changed source files. Full Gradle compilation remains unverified because the Gradle 9.3.1 distribution cannot be downloaded in this environment.


## Web theme synchronization (December 2026)

- The server `users.theme` preference is authoritative for both clients. Android now reads `AppUser.theme` on authentication/session refresh and saves appearance changes with `PUT /api/auth/preferences`; it no longer uses one device-global theme override.
- Android supports all seven theme IDs from the updated web app: `light`, `dark`, `cream-blue`, `midnight-blue`, `obsidian-amber`, `mulberry`, and `neumorphic` (Clay).
- The updated site applies raised/pressed clay styling across its color themes. Android mirrors the same neutral clay canvases, elevated cards, tactile button elevation, and refreshed login composition using native Compose components.
- The updated web ZIP did not add or remove API routes: the current route contract remains 77 server routes / 77 Android routes. The web database change in this update adds `neumorphic` to the accepted theme IDs.

## Reconciliation with latest web upload (`ledger(4).zip`, 12 December 2026)

- Re-ran `tools/verify_api_contract.py` against the latest `server/api.ts`: **77 server routes / 77 Android Retrofit + SSE routes**, no intentionally unsupported routes. The latest `server/api.ts` is identical to the preceding web snapshot; no request routes were added or removed.
- Compared the theme catalogue in `src/utils/theme.ts` with `AppThemeMode`: all seven IDs match, including `neumorphic` (Clay).
- Android appearance is now stored in the authenticated user profile via `PUT /auth/preferences`; session refresh applies the server-returned `user.theme`. The Profile label states that the preference is account-synced, not device-local.
- The latest web `server/db.ts` accepts `neumorphic`. The companion web patch additionally calls `notify('users')` after ordinary user preference updates so already-authenticated Android clients receive the existing SSE event and refresh `/auth/me`. It contains a test asserting both preference updates broadcast a `users` event.
- The native importer now exposes review/edit controls for all six import plan groups, employee and existing-loan selectors, duplicate actions for salary/loan rows, cash-treatment choices for repayments, fund allocation, and validation after edits. Inferred cashbook fields are visibly marked for review.
- The native audit area now separates Audit chain, Edits & voids, and Period locks, with filtering/search, copy-hash, and load-more presentation bounded by the backend's fixed audit result limit.
- Clay styling is adapted using each theme's matching base surface, elevated card surfaces, rounded shapes, tactile button elevations, and filled/inset field containers. The native UI remains intentionally native and is not pixel-identical to the responsive web UI.

See `ANDROID_WEB_PARITY.md` for the feature-by-feature pairing and verification limits.


### Final web upload branding sync (`ledger(5).zip`, 12 December 2026)

- The final web upload changes `src/brand.ts`, `src/components/LoginScreen.tsx`, `src/index.css`, and adds the final full and emblem logo assets. It does not change `server/api.ts`, server database code, API routes, or JSON request/response contracts compared with `ledger(4).zip`.
- Android now uses the final full logo on the login screen, final emblem for the launcher icon, app name `Pace IT Ledger`, and tagline `Solution for technology.`
- The installed package ID is deliberately unchanged (`com.aistudio.incomeexpense.qkzmvn`) so users can install a signed upgrade over the existing application.
