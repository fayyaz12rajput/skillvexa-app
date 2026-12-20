# Skillvexa — Play Data Safety form draft answers

Verify against final build/SDKs before submitting; answers must match reality.

## Data collected / shared
- Personal info — Name: collected (profile), shared with Google (Firebase)
  as service provider, not sold. Required for account; guest mode optional.
- Personal info — Email address: collected (Firebase Auth), shared with
  Google service provider, not sold.
- App activity — App interactions: collected (Firebase Analytics events:
  screens, enroll, lesson/quiz completion, ad impression/click; search
  query text NOT sent, only length), shared with Google.
- App activity — Other user-generated content: AI Tutor question + course
  context sent to Skillvexa backend proxy to answer; declare if backend live.
- App info & performance — Crash logs, Diagnostics: collected
  (Crashlytics/Performance), shared with Google.
- Device or other IDs: collected (advertising ID via AdMob, Firebase
  installation ID), shared with Google/AdMob for ads/analytics.
- Location, contacts, photos, files, messages, health, financial: NOT collected.
- Passwords: handled by Firebase Authentication; app does not store plain text.

## Practices
- Data encrypted in transit: Yes (HTTPS/TLS; usesCleartextTraffic=false).
- Data deletion: Yes — in-app Settings > Delete Account & Data deletes
  Firestore profile/enrollments/meta + Firebase Auth user + local data.
  Web path: DELETE_ACCOUNT_URL page (publish docs/delete-account.md) +
  email mfayyazrajput1@gmail.com.
- Account creation: Yes (email/Google) + guest mode without account.
- Data sold: No. Third parties = Google service providers (Firebase,
  AdMob, YouTube). YouTube viewing data under Google/YouTube policy.
- Independent security review: No (do not claim).
- Families/children: not directed to children; target audience 18+.
