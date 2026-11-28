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
| About/Terms/Sync | Existing | Compare web copy and behavior; Premium navigation removed and legacy CTA routes to Medical Feeds |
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


## Update — Medical Feeds parity pass (2026-11-28)
- Added locally saved composer drafts (title/content/resource/hashtags/category/type) and restoration on reopening; attachment bytes are not persisted.
- Added Android share chooser for posts, video open/play handoff, category-specific WhatsApp links.
- Added threaded replies, comment edit/delete/report, and paginated comment loading.
- Added community member directory with search, profile detail, follower/following list views, and recent post previews.
- Added community activity notifications with mark-read and post-focused feed navigation.
- Commits: `0af0c52`, `c833554`, `c26fcad`, `3622095`, `dc4b690`, `50b9004`, `dbe009b`, `5476243`, `ba3de5f`, `fc7c510`, `c6c2eac`, `bf3efa5`, `a8a73c7`, `c208bd1`, `06c9668`, `94780c8`.
- Build verification: PR workflow `46182320910` is queued for this branch update; do not mark verified until it completes.
- Remaining parity work: profile editing/avatar/cover support, proper media viewer, category/post feature controls for admins, suggested scholars UX, more robust notification/error states, and test the entire feed on device.
- No Supabase schema changes or production merges.


## Update — Medical Feeds parity expansion (2026-11-28)
- Expanded composer to up to four selected image/video/PDF attachments and cleaned uploaded orphan media on failed publishing.
- Session verification now happens before publishing and keeps the draft open instead of discarding text.
- Added post hashtags rendering/editing, public-vs-department visibility, image full-size preview, author avatars and direct profile navigation.
- Community directory now includes department/academic-level filters and pagination; profile previews include recent posts, follower/following lists and follow refresh.
- Added current user's community profile editing and avatar/cover uploads (kept public contact information out of the Android editor).
- Added community activity notification list with mark-read and post-focused navigation.
- Admin controls now include featured pinning, feed reports resolution (review/dismiss/remove/suspend/unsuspend) and category create/edit/activate/WhatsApp-link management.
- Remaining: test uploads and all actions against live backend, verify notification badge/realtime, native full video playback/media handling, profile completion, and any server-required payload/schema details.
- CI: Android workflow runs 46182320910 and 46182584453 have been observed; the first remains building and the second queued. Neither is yet a verified pass for the latest branch head.
- No production main merge or Supabase schema changes.


## Update — App-wide skeleton loading (2026-11-28)
- Added shared shimmer skeleton primitives and page-layout skeletons (dashboard, course library, materials, notifications, progress, results, premium subscription).
- Initial empty states now show skeletons on Dashboard, Courses, Study Materials, Notifications, and Progress for a brief startup window; cached content skips the skeleton. The timer is a temporary first-load heuristic because these Room-backed screens do not expose an explicit loading state yet.
- Results loading now uses a result-shaped skeleton instead of a centered spinner.
- Tutor Directory loading now shows tutor-card skeletons; Discover Scholars and Medical Feeds already had skeletons retained.
- Remaining loading indicators are action-specific (sync, payment, AI response, authentication) and are not page-start loading states. Additional screens should adopt explicit repository loading state before showing long skeletons.
- Build validation is pending: latest branch SHA 3aa219391404766b797eae1ebe746af9c6eb04d1; workflow run 46183976165 is queued.


## Update — Medical Feeds UI audit and Premium replacement (2026-11-28)
- Compared Android Medical Feeds screen structure against web `MedicalFeedsPage.tsx` and `MainLayout.tsx`: native single-column feed, sort/discipline/type/category chips, search, composer, author/profile entry, activity, member directory, post cards, media, comments, follow/save/reaction, and admin controls are present.
- Fixed Android feed compile errors found in CI: missing theme import in category dialog, undefined profile refresh callback, and missing composer visibility state. Visibility is now draft-persisted and included in the create-post payload.
- Polished the feed header for small-screen layouts by moving secondary actions into a horizontally scrollable action row.
- Added authenticated periodic unread feed-activity count refresh and immediate badge update when an activity item is marked read.
- Removed the Premium item from the Android navigation drawer/rail. Legacy upgrade/locked-material actions now navigate to Medical Feeds rather than a Premium purchase screen; legacy route references are redirected.
- Web's old `/subscription` path also redirects to feeds; its primary nav lists Medical Feeds and no Premium entry.
- **Additional edit parity fix:** native post editing now includes category and audience visibility (Public/Department), matching web's edit modal.
- **Not yet verified:** final Android compilation, live backend CRUD/media uploads, and device visual inspection. Native video playback currently hands off externally; web-specific sidebar/suggested-member layout is not reproduced on the native single-column screen. Poll creation is not present on either composer; the type filter can still filter existing poll posts.
- Production `main` remains untouched.


## Current verification state
- The latest Android build attempt previously failed on three feed compile issues (theme import, profile callback, visibility state); those were fixed and pushed.
- Subsequent workflow runs are still queued on GitHub Actions; no passing build or APK artifact is available for the current feature-branch head yet.


## Update — Tutor Booking student flow (2026-11-28)
- Replaced the native read-only Tutor Directory with a student-facing Tutor Booking experience: searchable tutor directory, availability filters, tutor profile details, booking request form (course/topic/duration/date/time/location/notes), authoritative fee display, and My Bookings.
- Booking list includes status filters, private tutor bank details, copy account number, payment evidence (reference/note/JPG/PNG/WebP/PDF upload capped at 5 MB), receipt recovery/finalization, signed receipt viewing, and cancellation with reason.
- Added native Tutor Booking Edge Function client using the existing Supabase JWT and existing token-refresh retry. No backend/schema change; uses existing `tutor-api` actions and existing public directory view.
- **Still to synchronize:** tutor-side workspace/profile and bank setup, tutor booking confirmation/completion, admin tutor management, and device/backend verification.
- **Current build:** Android workflow is running for recent commits; no passing current-head build reported yet.


## Latest verification — 2026-11-28
- Latest PR-head commit: `e75f597d69c44c2a95d9c9196db930103815bfb`.
- Android Build Verification run `46188093458` completed successfully: Android build, unit-test step, debug APK generation, and artifact upload all succeeded.
- Tutor Booking now includes both student booking/payment/receipt/cancellation flows and tutor workspace/profile/private bank setup, tutor booking list, payment acknowledgement/confirmation, session completion, and cancellation.
- Remaining tutor work: native Admin tutor management (assignment/activation/suspension/removal and booking oversight) and authenticated live-backend/device QA. The successful CI build does not verify real Supabase action behavior or UI on-device.
- Medics AI is already present in Android (Tutor/Quiz/Summarize, authenticated Edge API, generated illustration display, formatted response rendering). The next parity pass should audit against web and improve only verified gaps.
- Production `main` and Supabase schema/data remain untouched; branch and draft PR only.


## Medics AI native parity pass — 2026-11-28
- Confirmed native Medics AI already calls the deployed `medrad-ai` Edge Function with the user's Supabase JWT; the existing Tutor/Quiz/Summarize modes and generated illustration rendering remain in place.
- Added web-parity empty-chat starter prompts and mode-specific input placeholder text; clarified mode labels and multidisciplinary header.
- Fixed retry behavior so a failed last user prompt is retried without duplicating that user turn in the request history. Clear-chat now empties the conversation cleanly and is disabled during a request.
- Remaining: richer web Markdown parity (tables, fenced code, links/quotes), authenticated live AI endpoint verification, request timeout UX, and device QA.
- CI is pending for this new UI commit; previous branch-head Android build passed before this change.


## Medics AI completion pass — 2026-11-28
- Polished the native Medics AI screen with clearer mode descriptions, improved conversation layout, responsive message widths, copy-answer action, confirm-before-clear, and retry feedback.
- Preserved authenticated requests to the existing `medrad-ai` Edge Function; no Gemini keys or service-role credentials are stored in Android, and no backend/schema changes were made.
- Supports Study Tutor, Quiz Maker, Summarize Notes, starter prompts, explicit question-bank retrieval prompt, 12-message request context, 6,000-character input cap, response skeletons, and generated study illustration display with response MIME metadata.
- AI chats are session-only and are not persisted to user accounts. Clinical-use disclaimer remains visible; use for education, not diagnosis/treatment.
- Current commit: `e6c45c5`; Android CI workflow run `46193713757` is queued for verification. Do not mark build pass until completed. Live endpoint behavior and on-device UX still require real-account QA.
