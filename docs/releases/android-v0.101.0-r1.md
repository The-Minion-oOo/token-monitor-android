# Android v0.101.0 r1

I checked this build against desktop Token Monitor v0.101.0, including Hermes
Agent session grouping and per-model live timing on the Node Hub and Cloudflare Worker.

## What's new on Android

- **Sessions subtotal.** Select a tool in Sessions to see its tokens, estimated
  cost, and share of the selected period above the list. The subtotal uses the
  Hub's period totals, and applies across the selected period.
- **Project coverage.** Projects → Total shows a notice when the Hub reports
  missing all-time project detail. The app displays the project rows included
  in the Hub snapshot. Desktop can retrieve the separate all-time project pages.

## Updating

Use **Settings → App updates**, or install the signed APK over your current
installation. I checked the signed upgrade from v0.100.1 r1 on an Android 8
emulator. Device testing for this release was on emulators.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
