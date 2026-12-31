# Android v0.117.0 r1

I updated Android for desktop Token Monitor v0.117.0. The phone can now show how busy your computers are, replay the leaderboard day by day and make a video of your recap.

## Added

- **System status** shows CPU, memory, GPU, network and disk for every computer that shares them, with charts and a short version for Home. It is off at first, as on the desktop. Turn it on in Settings, under Main dashboard. The Hub and each computer need desktop v0.117.0, and the page lists the steps.
- **Rank trends** replays how people moved on the monthly and all-time leaderboard, day by day. Play it, pause it, or drag to a day. Tap someone to follow their line.
- **Recap video** turns your recap into a silent video, about a minute long, in portrait, square or wide. You choose whether it shows costs and names. It is made on your phone and goes nowhere until you share or save it.

## Improved

- In Live Flow, finished sessions keep their place when late usage arrives, and a computer that only helped is shown before one that has nothing to do with the work.
- Refreshing a long leaderboard needs about half as many requests.
- On the Pages widget, the status moves up when the date and time are below it, and turning Live on or off no longer shifts anything.
- Android's list of widgets shows pictures of the real widgets.
- The total on the small Usage widget stays large at every height.

## Fixed

- The small Usage widget no longer cuts words off, and the time of the last update always shows.
- The Usage widget shows the whole line when a connection has no limits.
- The Pages widget writes billions as 7.6B instead of 7616M, and the week's cost is no longer cut off.
- The "%" in the widget's limits keeps its right edge.

## Updating

Open **Settings → App updates** to install the signed APK. I tried Rank trends and the recap video on my phone. I also checked this version on Android 8, 16 and 17 emulators, and installed it over v0.116.0 r1 on the Android 17 one, where the saved pairing and theme carried over.

[Install and update](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/INSTALL.md) ·
[Privacy](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/SECURITY.md) ·
[Validation](https://github.com/The-Minion-oOo/token-monitor-android/blob/main/docs/VALIDATION.md)
