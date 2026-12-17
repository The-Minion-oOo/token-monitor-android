# Android v0.109.0 r4

I improved saved-Hub recovery and made scheduled widgets able to refresh over an approved home network after a restart and first unlock.

## What's new

- Connection settings can retry a saved-Hub read or guide you through resetting pairings when Android can no longer read them.
- **Yesterday** is available in the dashboard's date menu and as a default range. It uses the previous calendar day in your phone's time zone.
- Live widgets show the last confirmed reading time. A brief dashboard recreation keeps the active stream, and expired Live frames can return to the saved reading.
- Widget timestamps follow your phone's clock format and the app's language. Widget refresh preferences carry over when you update a verified Hub secret.

## Updating

Use **Settings → App updates** or install the signed APK over your current installation. The desktop baseline is Token Monitor v0.109.0.

If you use your Hub over your home network without Tailscale, tap **Confirm home network** in **Settings → Connection** once after updating so your widgets can refresh.

I verified the signed update from r3 on my phone. After restarting and unlocking it, I manually ran the restored widget job and got a fresh reading over Home Wi-Fi before opening Token Monitor.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
