# Android v0.109.0 r3

I finished the second dashboard polish pass. All text written by the app is
translated into the 11 language packs, and I corrected about 1,800 existing
translations. Usage figures keep Western digits.
Swipe to move between dashboard views in your chosen order, with dots above the
footer. When the large total scrolls away, a compact total appears in the
header. Dates are easier to scan, and the Trends and connection screens fit
better on 360 dp phones.

- Widgets show the reported reset or expiry date and time. The Pages widget
  returns to its saved reading when a Live hour ends normally.
- Editing a saved Hub preserves the encrypted registry if Android cannot
  open it. The Devices screen can show rows with missing or repeated IDs.
- Session grouping runs off the UI thread. Rolling totals reuse unchanged
  history and advance to the next day while the dashboard is open.

Desktop compatibility stays at Token Monitor v0.109.0. See
[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md).

I verified the signed upgrade from r2 on an Android 8 emulator. The saved Hub
and appearance preference survived, and the dashboard loaded fresh Hub data.
I did not phone-test this build.
