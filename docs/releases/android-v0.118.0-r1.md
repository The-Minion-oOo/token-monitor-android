# Android v0.118.0 r1

I updated Android for desktop Token Monitor v0.118.0. The phone can now pair by scanning a QR code, find your Hub again when its home address changes, and show how full your computers' drives are.

## Added

- **Scan to pair.** Point the camera at a pairing QR code, or choose a saved picture of it. You check the address before anything connects. For now only [Token Monitor Rust](https://github.com/The-Minion-oOo/token-monitor-rust) shows such a code, under Pair phone. A code can also carry the Tailscale and the home Wi-Fi address together, so one scan covers home and away. Token Monitor Rust is getting that next. With the original desktop app you pair by hand, as before.
- **Your Hub, found again.** Routers sometimes give a computer a new home address. The app now looks for your Hub on the home network. If the Hub can prove that it knows your secret, the app switches by itself. Token Monitor Rust's Hub can do that. For any other Hub, the app shows what it found and asks you first. It also tells you when that may be a different Hub, for example because two run on the same computer.
- **Storage in System status** shows what each computer uses and has available, on the page and on Home. You can also sort by it. That computer needs desktop v0.118.0.
- **Vercel AI Gateway limits** show your Token Pass with the money behind it, its 5-hour limit and your Gateway credits.

## Improved

- When a tool has several accounts and emails are hidden, each one is named by its masked email, such as w\*\*\*k@example.com. That helps with the several Antigravity logins the desktop can now read.
- Your desktop can recognize your phone as the same one on Wi-Fi and Tailscale. For that, the app sends your own Hub a random label that says nothing about the phone. Token Monitor Rust is getting a view that uses it.
- OpenCode subagents sit under the session that started them.
- A provider that works with an API key now says "Update API key" or "Add API key" instead of asking you to sign in.
- With Chinese, Japanese or Korean number units, tools and models on Home keep their decimals.

## Fixed

- A session stays marked as finished while its tool is still open.

## Updating

Open **Settings → App updates** to install the signed APK. Your pairing and settings stay. I tried a test build on my phone with the original desktop app and with Token Monitor Rust, on home Wi-Fi and over Tailscale, and scanned a real code. I also checked this version on Android 8, 16 and 17 emulators, and installed it over v0.117.0 r1 on the Android 17 one, where the saved pairing and theme carried over.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Privacy](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/SECURITY.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
