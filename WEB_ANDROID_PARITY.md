# Web-to-Android parity ledger

Master: josephDauda/MedRad-study-web main
Target: josephDauda/MedRad-study-app-V2 feature/web-mobile-parity-audit
Audit date: 2026-11-28

## Web changes inspected
- a3913f32 — Add Medics AI and unify academic profiles
- 8bd13cc3 — Show only verified Supabase members in Scholars directory
- e46a8ecc — Deploy medical feeds social redesign and profile improvements
- c9abdff1 — Finalize Medics Study Hub UI and session fixes
- f95a3ee7 — Fix mobile modal sizing and compact About layout
- 81249885 — Polish mobile dock icon backgrounds and active state
- 801cb3ea — Make tutor entry icon clearly visible and polished
- eab2fa10 / b2afd5a8 — Secure native bearer auth support for Medics AI

## Current Android parity
| Area | Status | Remaining |
|---|---|---|
| Auth/session | Existing | Validate secure edge-function auth, preserve login |
| Dashboard | Existing | Compare latest web widgets/cards |
| Courses/CBT | Existing | Topic exam, course filters, library and results audit |
| Materials | Existing | Reader, format, downloads/links audit |
| Medical Feeds | Advanced native feed integrated | Verify parity details and feed activity/profile surfaces; web-only admin moderation audit |
| Discover Scholars | Basic directory/search | Profile detail, follow/connection, editing, verified-user parity |
| Tutors | Directory with search/availability filters | Booking request, My Bookings, payments/receipt, cancellation, tutor workspace/onboarding/admin |
| Medics AI | Tutor/Quiz/Summarize, authenticated Edge API, generated image display | Rich Markdown formatting added; verify build and further structured-response parity |
| Notifications | Existing | Social feed activity and activity read state |
| Creative Studio | Missing | Templates, editor, customization, export/save |
| Admin | Existing console | Feed moderation, categories/reports, tutor/booking management and web-only controls |
| About/Terms/Premium/Sync | Existing | Compare web copy and behavior |
| Theme/navigation | Existing | UI parity audit |
| Skeleton/empty/error/success | Uneven | Consistent polished states |

## Verification standard
A feature is complete only when real authenticated/backend behavior, loading/empty/error/success states, and build/tests are verified. Preserve existing accounts, auth, database schema/data and production main. Reuse shared backend and secure existing sessions. Record blockers; do not add fake features.

## Sync protocol
For each web main commit: inspect changed files and feature impact, update this ledger, port affected UI and behavior to native Android, test and build, fix failures, and push the feature branch.

## Update — 2026-11-28 integration batch
- Integrated advanced Medical Feeds from `feature/android-medical-feeds-upgrade` via PR #2 into parity branch (commit `e3994571`).
- Added authenticated feed API bridge, composer and attachment upload, feed pagination, follow controls, edit/delete/report actions, attachment previews, and animated skeletons.
- The source branch had a passing Android build (`46123001494`); integrated build verification is running (`46180734314`).
- Production `main` remains untouched. Integration is limited to the parity branch.

## Update — Medics AI rendering batch (2026-11-28)
- Added in-chat display for backend-generated study illustrations (Base64 image payload decoded to bitmap) in commit `8ed93e3`.
- Added formatted response rendering for headings, bullet/numbered lines, and bold emphasis in commits `7865161` then syntax/escaping correction `5305333`.
- Latest Android CI run for `5305333` queued: `46181168288`. Do not mark build passed until CI completes.
- Medical Feeds screen audit confirms native actions for sorting (For You/Latest/Trending/Following/Saved), disciplines/type filters, post creation/media, reactions, comments, bookmarks, follow, edit/delete/report, and pagination. Verify remaining activity/member profile/admin parity separately.


## Update — Tutor directory usability batch (2026-11-28)
- Added local search across tutor name, level, degree, specialty and bio.
- Added availability chips (All / Available / Busy), filtered count and no-results guidance.
- This is read-only directory behavior; no booking writes or backend/schema changes were introduced.
- Commits: `5f2cb5c` (initial UI), `78b9254` (syntax correction), `a2fcab2` (filters connected), `7938775` (filtered list/empty state).
- Android CI run `46181331167` is still in progress for an earlier commit in this batch; a later push should trigger another verification run.


## Update — Discover Scholars directory refinement (2026-11-28)
- Added department and academic-level filters derived from live directory data; chips horizontally scroll on small screens.
- Search now also matches profile bios. Empty-state guidance covers filter/search combinations.
- Replaced spinner-only loading with three card skeletons, preserving refresh/retry and read-only Supabase query behavior.
- Commit: `1e96900`. No backend writes/schema changes.
