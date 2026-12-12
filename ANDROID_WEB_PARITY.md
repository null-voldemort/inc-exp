# Android ↔ Web Pairing Review

**Comparison source:** `ledger(5).zip`, supplied 12 December 2026.  
**Android source:** this project.  
**Review scope:** server route contract, themes/preferences, importer workflows, audit tools, native design adaptation, and release/build constraints.

## Contract result

- Compared with `ledger(4).zip`, the final `ledger(5).zip` changes the brand slogan, login logo/layout, logo assets, and a small clay-stage presentation detail. The server and API source files are unchanged.
- The route checker reports **77 server routes / 77 Android Retrofit + SSE routes**, with no intentionally unsupported routes.
- The web database already accepts the `neumorphic` theme ID; Android supports the same seven account theme IDs.
- Android reads the user profile's `theme` and saves changes through `PUT /auth/preferences`. It refreshes `/auth/me` when the existing `users` SSE event arrives.
- Important live-sync note: the supplied latest server still does not emit a `users` event from `updateUserPreferences()`. Android now refreshes `/auth/me` when returning to the foreground, so web-side theme changes are picked up when the user returns to the app. Instant refresh while Android remains open requires the companion server patch described in `LIMITATIONS.md`.

## Feature pairing

| Web feature | Android counterpart | Pairing status / native difference |
|---|---|---|
| Dashboard and summaries | Dashboard | Uses the same summary endpoints and account context. Native charts/layout differ. |
| Daily Ledger, filters, transaction detail | Spreadsheet-style Transactions and detail screen | Uses server pagination and existing transaction endpoints. Native navigation and table layout differ from web tables/modal URLs. |
| New transaction / edit / void | Compose Entry Wizard and Transaction Detail | Uses existing server permissions and validation; server remains authoritative. |
| Sheet / statement | Statement Sheet | Date presets/custom range, summary, category drill-down, XLSX/CSV and itemized PDF; PDF is capped at 5,000 rows for device memory safety. |
| Employees and profile | Staff list and profile tabs | Overview, paged voucher history, Salary, Loans/Advances, and Document Vault. Secondary employee finance feeds remain limited by the server's unpaginated list endpoints and are filtered on-device. |
| Salary, advances, loans, rent | Finance tabs | Read-only financial feeds with approved write actions routed through the Entry Wizard; rent-item configuration remains in Admin. |
| Excel Import Wizard | Admin workbook import review | Supports entries, employees, salary/advance payments, loans, repayments and rent items; row edits, guessed-value warnings, existing-row actions, employee/loan/fund selectors, payer/fund allocation, server revalidation and admin-password commit. Native cards/dialogs are adapted for mobile rather than reproducing the web grid layout. |
| Backup, restore, database wipe | Admin backup and wipe screens | Uses the same endpoints and confirmation/password requirements. Native confirmation dialogs differ from web portals. |
| Audit integrity | Admin → Audit chain / Edits & voids / Period locks | Search, event filtering, hash-chain verification, copy-hash actions, transaction drill-in, period lock/unlock. The API's existing audit response cap remains authoritative. |
| Themes and clay styling | Seven account themes and native raised/pressed surfaces | IDs match exactly. Compose mirrors palette, clay-neutral bases, elevated cards, tactile buttons and filled/inset fields; it is a native adaptation, not pixel-identical CSS. |
| Login/profile/security | Native login, Father Mode, profile and security controls | Authentication and permissions remain server-authoritative. Native screen composition differs responsively from desktop web. |

## Final web branding carried into Android

- App display name: `Pace IT Ledger`.
- Login logo: uses the final web `logo-full.png` asset.
- App launcher emblem: uses the final web `logo-emblem.png` artwork.
- Slogan: `Solution for technology.`
- The Android package ID remains unchanged (`com.aistudio.incomeexpense.qkzmvn`) to preserve update compatibility.

## Theme IDs (exact match)

`light`, `cream-blue`, `dark`, `midnight-blue`, `obsidian-amber`, `mulberry`, `neumorphic`.

## Known platform/API constraints

- The API source has no pagination for several secondary resources (employees, salaries, loans, advances, rent, audit/activity/security). Android cannot add server pagination without a server API change; it filters the returned snapshot locally.
- Full browser URL-addressable nested modal history is not reproduced in native Compose navigation.
- A desktop web grid becomes a scrollable native table or mobile review cards/dialogs where appropriate.
- Receipt upload requests must still respect the backend JSON body cap; Android's existing image compression / PDF size guard remains in place.
- PDF statement export is intentionally bounded at 5,000 transactions; server-streamed XLSX/CSV are the safe option for large periods.

## Verification status

- Route contract checker: **passed (77/77)**.
- Web/Android theme-ID comparison: **passed (7/7)**.
- Kotlin/Android compilation: not verified in this environment. The bundled Gradle wrapper cannot download Gradle because `services.gradle.org` fails DNS resolution; the container also has no Android SDK. The standalone Kotlin 1.9 parser attempt was not reliable for this Kotlin 2.4.21/Compose project and is not counted as a pass.
- Gradle compile, JVM unit tests, Android Lint, emulator tests, and live-backend interaction: **not executed in this environment** because the Android SDK and cached Gradle 9.3.1 distribution are unavailable, and `services.gradle.org` cannot be resolved from this environment.

A successful CI build/test run against the target backend and a real-device acceptance pass are still required before describing this as fully runtime-verified or production-ready.
