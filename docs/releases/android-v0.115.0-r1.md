# Android v0.115.0 r1

I updated Android for desktop Token Monitor v0.115.0 and added features that were still missing on the phone.

## Added

- **Live Flow** shows which computer works on which project and session right now, with live speed.
- **Community leaderboard** opens the desktop's public ranking, with profiles, search and a list of people you follow. The app contacts it only after you allow it, and it sends none of your usage. To join, use the desktop app.
- **Tool health** in Devices tells you why a tool shows no usage or old numbers.
- **Subscription summary** in Limits shows what your plans cost by month, year or in total, a 12-month chart, and how your usage at API prices compares with what you paid.
- **Release notes** are now in the app. **Settings → App updates** shows what an update brings, including versions you skipped, and what changed in the version you have.
- **Trends filter** charts only the tools or models you choose.
- **Usage export** in Trends saves your daily usage by tool or model as a CSV file.
- **New themes**: the desktop's neutral Light and Dark can follow your phone, and Colorful brings livelier icons and charts to the Default look.
- **Every limit on Home** lists all accounts and limits with bars. Turn it on in **Settings → Main dashboard**.
- **Help and feedback** in Settings opens the GitHub forms for a bug report or a feature idea. The diagnostic report is there too.
- **Turkish lira** joins the display currencies.
- **Local number units** shorten large numbers in Chinese, Japanese and Korean.

## Improved

- Session details show which computer a session ran on and how many tokens each model used.
- Projects under Total shows the full list when a computer has too many projects for the Hub's short answer.
- Limits shows Claude's prepaid balance with its expiry dates, and MiMo's gift and cash balances.
- Popups share one style: a sheet that slides up from the bottom and closes with a swipe down.
- Swiping on from the last page brings you round to Home.
- The Recap card on Home says you can also watch it any time in Trends.
- Every desktop tool has its own icon, including GitHub Copilot, Kiro and Amp.
- WorkBuddy subagents appear under the conversation that started them.
- With a v0.115.0 Hub, the app downloads less when it connects.
- Tools calls Claude by the same name as the desktop.

## Fixed

- The Pages widget no longer stops updating on a page that shows Gemini CLI, Goose, LongCat or Manus.
- An account name that is an email address is shortened while account emails are hidden.
- Recap headings in Hindi and Bengali no longer split a word.
- The theme and currency choices highlight only the one you picked.

## Updating

Open **Settings → App updates** to install the signed APK. The two new pages join your list of views after an update. You can move or hide them in **Settings → Main dashboard**. I installed this update over v0.114.0 r2 on an Android 17 emulator, and the saved pairing and theme carried over. I also checked it on Android 8 and 16 emulators. I haven't tested it on my phone.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Privacy](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/SECURITY.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
