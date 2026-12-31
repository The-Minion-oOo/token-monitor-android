# Android v0.110.0 r2

I updated the **Tools** card on Home to show Ollama usage separately in token ranking when the Hub reports how many Codex tokens ran through Ollama.

- Day, Month and Total show those tokens under Ollama and subtract the same count from Codex. The overall token total stays the same.
- The Hub supplies a token count for this split. Cost ranking continues to use the Hub's existing accounting rows.
- Older Hubs, including stock desktop v0.110.0, keep this usage under Codex. Ollama attribution requires a Hub that sends the new count.

## Updating

Open **Settings → App updates** to install the signed APK. I verified the in-place upgrade from v0.110.0 r1 on an Android 8 emulator.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
