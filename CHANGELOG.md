# Changelog

## 2.1.0 (versionCode 18) — December 2026

### Design
- Accessible colors: income, expense, warning and hero-card text meet WCAG AA (4.5:1) in both themes; the hero card and widget use a darker emerald so white text reads clearly.
- Inter typeface with a clearer type scale; tabular figures for all money amounts.
- Bottom navigation shows text labels.
- Statistics: expense breakdown as bars with percentages (top 5 + "everything else") instead of a pie; one distinct color per category; month names on the trend chart axis plus a legend.
- Balance, income and expense animate to the new values when switching months (static when system animations are off).
- Dark theme: calmer containers and a clearer text hierarchy.
- Skeleton loading state and a proper error card; the mic pulse respects "Remove animations".

### Features
- Swipe a transaction to delete it, with Undo.
- "Back to the current month" button in the month header.

### Fixes
- The transaction editor no longer offers a third type labeled "Income" that actually created a transfer without a target wallet.
- The dashboard list is no longer covered by the floating buttons.
- Edge-to-edge without the window APIs deprecated in Android 15 (`setStatusBarColor`, `setNavigationBarColor`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`) flagged by Google Play.

## 2.0.0 (versionCode 17) — December 2026

### Security
- PIN brute-force protection: after 5 wrong PINs input pauses for 30 s, then 1 min, 5 min and 15 min. The counter survives app restarts and reboots and uses the monotonic clock, so changing the system time doesn't help.
- Screenshots and screen recording are blocked and the recent-apps preview is blank while a PIN is set (`FLAG_SECURE`).
- Biometric unlock now requires a strong (Class 3) sensor and a Keystore key that only works after a real biometric check (`CryptoObject`); enrolling a new fingerprint/face invalidates it. Biometric errors are shown, cancelling falls back to the PIN.
- Configurable auto-lock: immediately / 30 s / 1 min / 5 min.
- Constant-time PIN hash comparison; HTTPS-only network config; exchange-rate responses are size-limited and validated.
- App data is excluded from Android cloud backup; direct phone-to-phone transfer moves the database together with the PIN.

### Data
- CSV: formula-injection guard, multi-line descriptions, UTF-8 BOM for Excel, 10 MB / 100 000-row limits, duplicate skipping with an import report, all-or-nothing import, export for a chosen year.
- Full JSON backup and restore of wallets, transactions, goals, categories, limits and recurring payments (validated before anything is replaced).

### Features
- Month navigation on the dashboard and in statistics; the balance is the running balance at the end of the selected month.
- "Year at a glance" card with year-over-year comparison.
- "Recognize speech on device only" option for voice input.
- New Year app icon.

### Fixes
- Monthly recurring payments created on the 29th–31st no longer drift to the 28th after February; no payments are created after a rule's end date.
- The lock screen no longer keeps the previous PIN in the field after unlocking.

### Development
- GitHub Actions CI (unit tests + debug builds of both flavors), Dependabot, Compose UI tests for the lock screen, on-device CSV import tests.
- `gradle.properties` no longer hard-codes a local JDK path.
- Privacy policy updated (exchange-rate requests, permissions, backups, offline voice).
