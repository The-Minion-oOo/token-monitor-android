# Android v0.103.0 r1

I updated Android for desktop Token Monitor v0.103.0.

## Antigravity quotas

- **Saved readings.** Home and Limits keep the last reported CLI quota visible
  and label it **Unavailable** when the desktop can’t refresh it.
- **Sign-in status.** The updated Hub combines empty signed-out rows from
  multiple devices into one. Actual quota readings stay separate by device.

Desktop now defaults to **CLI only**. To resume quota updates for linked Google
accounts, choose **Auto** or **Linked accounts only** in desktop **Settings →
AI Tool Limits → Antigravity → Connection**.

## Updating

Use **Settings → App updates** or install the signed APK over your current
installation. I verified the signed upgrade from v0.102.1 r1 on an Android 8
emulator. Device testing for this release was on emulators.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
