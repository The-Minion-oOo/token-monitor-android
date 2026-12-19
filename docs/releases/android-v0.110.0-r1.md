# Android v0.110.0 r1

I checked Android against desktop Token Monitor v0.110.0 and its Cloudflare Worker.

- Limits shows Gemini app quotas under **Gemini**. When the Hub reports two Gemini accounts, their five-hour and weekly limits stay separate.
- Hermes Agent shows the allowance windows and credit balance reported by its Hub.
- I verified that Today and Month roll over at the reporting device’s local boundary when it stops tracking a tool, while All Time keeps its earlier usage.

## Updating

Use **Settings → App updates** or install the signed APK over your current installation. I verified the signed upgrade from v0.109.0 r4 on an Android 8 emulator. I used emulators for the release device checks.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
