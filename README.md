<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-banner-dark.webp">
    <img src="docs/images/readme-banner-light.webp" alt="Token Monitor for Android. Your desktop usage, in your pocket: Home, Trends and Limits screens and the Pages widget, shown with made-up data." width="100%">
  </picture>
</p>

<h1 align="center">Token Monitor for Android</h1>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases/latest"><img src="docs/images/readme-download.png" alt="Download for Android: signed APK for Android 8 or newer" width="300"></a>
  <a href="docs/PAIRING.md"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-pair-dark.png"><img src="docs/images/readme-pair-light.png" alt="Pair with your desktop over Tailscale, Wi-Fi or HTTPS" width="300"></picture></a>
</p>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/actions/workflows/android.yml"><img alt="Android checks" src="https://github.com/The-Minion-oOo/token-monitor-android/actions/workflows/android.yml/badge.svg?branch=main"></a>
  <img alt="Android 8 or newer" src="https://img.shields.io/badge/Android-8%2B-2d7a66?style=flat-square&logo=android&logoColor=white&labelColor=1b2733">
  <img alt="Desktop baseline v0.116.0" src="https://img.shields.io/badge/Desktop-v0.116.0-2d7a66?style=flat-square&labelColor=1b2733">
  <a href="LICENSE"><img alt="MIT license" src="https://img.shields.io/badge/license-MIT-2d7a66?style=flat-square&labelColor=1b2733"></a>
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases"><img alt="Public release asset downloads (dated snapshot)" src="docs/images/downloads-badge.svg"></a>
</p>

<p align="center">
  <a href="#the-desktop-dashboard-made-mobile">Screens</a> ·
  <a href="#widgets-that-keep-up">Widgets</a> ·
  <a href="#get-started">Get started</a> ·
  <a href="#connection-and-privacy">Privacy</a> ·
  <a href="CHANGELOG.md">What changed</a> ·
  <a href="README.zh-CN.md">简体中文</a> ·
  <a href="docs/LANGUAGES.md">Languages / भाषाएँ / ભાષાઓ / భాషలు</a>
</p>

> [!TIP]
> **New in v0.116.0 r1:** Live Flow shows a session's subagents and the computer each one runs on, also when T3 Code hands work to another one. The widgets are tidier, and the app has a new icon.
> [Release notes](docs/releases/android-v0.116.0-r1.md).

## The desktop dashboard, made mobile

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-screens-dark.webp">
  <img src="docs/images/readme-screens-light.webp" alt="Five app screens with made-up data: Home with totals and limits, a tool's spending and models, Trends with streaks and the activity heatmap, Limits, and Projects." width="100%">
</picture>

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/receipt.png" width="28" height="28" alt=""><br><b>Know what you paid</b><br>Subscriptions, top-ups, dated payments and the next renewal.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/gauge.png" width="28" height="28" alt=""><br><b>Understand your quota</b><br>Reset credits, expiry and detailed provider token counts.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/pin.png" width="28" height="28" alt=""><br><b>Your rows, your order</b><br>Pin, reorder or hide tools, quota windows and provider details.</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/pie.png" width="28" height="28" alt=""><br><b>Tool spending</b><br>Tap a tool for its share of cost, its token mix and its models.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/report.png" width="28" height="28" alt=""><br><b>Weekly report</b><br>Preview a picture of the last seven days and share it.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/flame.png" width="28" height="28" alt=""><br><b>Streaks</b><br>Compare your current and longest activity streaks in Trends.</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/coins.png" width="28" height="28" alt=""><br><b>Your currency</b><br>Automatic or manual exchange rates. Balances keep their own currency.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/zap.png" width="28" height="28" alt=""><br><b>Recent speed</b><br>Optional token burn per model. Session averages stay separate.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/shield.png" width="28" height="28" alt=""><br><b>Safer diagnostics</b><br>Preview the report before sharing. No addresses, secrets or chat text.</td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/icons/globe.png" width="28" height="28" alt=""><br>
  <b>Twelve languages</b><br>
  English ·
  <a href="README.gu.md">ગુજરાતી</a> ·
  <a href="README.hi.md">हिन्दी</a> ·
  <a href="README.zh-CN.md">简体中文</a> ·
  <a href="README.zh-TW.md">繁體中文</a> ·
  <a href="README.ko.md">한국어</a> ·
  <a href="README.ja.md">日本語</a> ·
  <a href="README.pt-BR.md">Português (Brasil)</a> ·
  <a href="README.es.md">Español</a> ·
  <a href="README.bn.md">বাংলা</a> ·
  <a href="README.ta.md">தமிழ்</a> ·
  <a href="README.te.md">తెలుగు</a><br>
  <sub>Every screen, message and widget is translated. Numbers read the same in every language.</sub><br>
  <a href="docs/LANGUAGES.md">Language settings</a>
</p>

<p align="center">It covers the desktop's accounts and providers, including Muse, Ollama and
Volcengine quotas. <a href="docs/DESKTOP_PARITY.md">Desktop feature coverage</a></p>

<p align="center"><sub>Every picture is a capture of the app with made-up accounts, devices, projects
and usage. Dark mode shows the Default theme and light mode shows Porcelain.
<a href="docs/DEVELOPMENT.md#showcase-captures">How the pictures are made</a></sub></p>

## Widgets that keep up

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-widgets-dark.webp">
  <img src="docs/images/readme-widgets-light.webp" alt="The Pages widget's four pages with made-up data: Overview with totals and tool share, Limits with account windows and resets, Breakdown with tools and models, and Activity with a seven-day chart and heatmap." width="100%">
</picture>

<table>
  <tr>
    <td align="center" valign="top" width="50%"><img src="docs/images/icons/pages.png" width="28" height="28" alt=""><br><b>Token Monitor · Pages</b><br>Four pages in one fixed card. Tap the left or right edge to switch. It asks for a 4×2 space.</td>
    <td align="center" valign="top" width="50%"><img src="docs/images/icons/resize.png" width="28" height="28" alt=""><br><b>Token Monitor · Usage</b><br>A summary that rearranges itself as you resize it, from a small tile to a full card.</td>
  </tr>
</table>

<p align="center">Both widgets follow the app's theme.</p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-themes-dark.webp">
  <img src="docs/images/readme-themes-light.webp" alt="The Pages widget Overview in the Default, Obsidian and Porcelain themes." width="100%">
</picture>

### Keep widgets current without opening the app

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/refresh.png" width="28" height="28" alt=""><br><b>Refresh</b><br>One update, when you tap it.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/live.png" width="28" height="28" alt=""><br><b>Live</b><br>Every 30 seconds for up to an hour. Stop it from the widget or its notification.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/clock.png" width="28" height="28" alt=""><br><b>Background refresh</b><br>Every 30 or 60 minutes. Off by default, and Wi-Fi only.</td>
  </tr>
</table>

Turn on background refresh in **Settings → Home-screen widget**. If a read fails,
the widget keeps the last numbers and marks them as old. On supported unlocked
Samsung phones with Android 17 or newer, Live can also show a status-bar chip.

<p align="center"><a href="docs/WIDGETS.md">Widget guide</a> · <a href="docs/WIDGETS.md#background-refresh">Background refresh and data use</a></p>

## Get started

<img src="docs/images/icons/download.png" width="20" height="20" alt=""> **Install:** on Android 8 or newer, download the signed APK from
[Releases](https://github.com/The-Minion-oOo/token-monitor-android/releases/latest).
Already installed? Use **Settings → App updates**. Not ready to pair? Choose
**Try sample data** on the welcome screen.

<img src="docs/images/icons/desktop.png" width="20" height="20" alt=""> **Turn on the Hub:** in desktop [Token Monitor](https://github.com/Javis603/token-monitor),
open **Settings → Multi-device Sync** and choose **Host Hub**. Then pick how your
phone reaches it:

<a id="home-wi-fi-setup"></a><a id="tailscale-setup"></a><a id="internet-https-setup"></a>
<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/wifi.png" width="28" height="28" alt=""><br><b>Home Wi-Fi</b><br>The simplest. Phone and desktop on the same home network.<br><a href="docs/PAIRING.md#home-wi-fi"><kbd>Set up home Wi-Fi</kbd></a></td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/tailnet.png" width="28" height="28" alt=""><br><b>Tailscale</b><br>At home and away, through your own private network.<br><a href="docs/PAIRING.md#tailscale"><kbd>Set up Tailscale</kbd></a></td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/internet.png" width="28" height="28" alt=""><br><b>Internet (HTTPS)</b><br>For a Hub you already run online. Off by default.<br><a href="docs/PAIRING.md#internet-https"><kbd>Set up HTTPS</kbd></a></td>
  </tr>
</table>

<p align="center">Use Home Wi-Fi and Tailscale together, and the phone picks whichever answers.</p>

<p align="center"><a href="docs/PAIRING.md">Pair guide</a> · <a href="docs/INSTALL.md">Installation and updates</a></p>

## What it shows

| View | Content |
| --- | --- |
| Home | Token and cost totals, account limits, tools, models, devices and recent sessions |
| History and trends | Day, week, month and custom ranges; activity heatmaps and charts by tool or model; a 3D recap of any year or month with a picture or video to share; usage export for spreadsheets |
| Projects and sessions | Searchable usage, running sessions and available context, speed and cache details |
| Live Flow | Which device works on which project and session right now, with recent speed and each session's subagents |
| System status | How busy each computer is: CPU, memory, GPU, network and disk, when it shares them with the Hub |
| Community leaderboard | The public ranking from the desktop app with daily rank trends, view-only and off until you allow it |
| Accounts and services | Provider allowances, reported spend and wallet balances, subscriptions and service status |
| Appearance | Default, Light, Dark, Obsidian, Porcelain, Calm dark and Calm light themes, desktop theme codes, text size and motion controls |
| Dashboard layout | Reorderable views you can swipe between, Home modules, tool filters and adjustable row counts |

Missing prices remain explicit rather than silently becoming zero. Details
appear only when the desktop Hub provides them; the app does not collect usage
or read prompt and response bodies itself.

[Desktop feature coverage](docs/DESKTOP_PARITY.md)

## Connection and privacy

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/eye.png" width="28" height="28" alt=""><br><b>Read-only</b><br>The app reads Hub data. It can't change desktop settings, usage or files.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/key.png" width="28" height="28" alt=""><br><b>Secrets kept safe</b><br>Hub secrets use an Android Keystore-backed store and stay out of backups.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/toggle.png" width="28" height="28" alt=""><br><b>You choose the routes</b><br>Home Wi-Fi and internet access are separate opt-ins. Internet Hubs need HTTPS and a public name.</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/noads.png" width="28" height="28" alt=""><br><b>No ads or analytics</b><br>Background refresh starts Off. The live stream stops when the app isn't on screen, unless Widget Live is on.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/verified.png" width="28" height="28" alt=""><br><b>Checked updates</b><br>You check for updates yourself. Downloads are verified before Android asks to install them.</td>
    <td align="center" valign="top" width="33%"><img src="docs/images/icons/chat.png" width="28" height="28" alt=""><br><b>Session titles</b><br>Shown only with desktop and device consent, and never on widgets. You can hide them on the phone.</td>
  </tr>
</table>

<p align="center"><a href="docs/SECURITY.md">Privacy and security</a> · <a href="SECURITY.md">Report a concern</a></p>

## Compatibility and validation

| | |
| --- | --- |
| Current release | [Android v0.116.0 r1](https://github.com/The-Minion-oOo/token-monitor-android/releases/tag/android-v0.116.0-r1) (`1160001`) |
| Desktop baseline | [Token Monitor v0.116.0](https://github.com/Javis603/token-monitor/releases/tag/v0.116.0) |
| Minimum Android version | Android 8.0 |

I checked the released Node and Worker Hubs and upgraded in place from
v0.113.0 r1 on an Android 17 emulator. The saved pairing and theme carried over.
[Validation](docs/VALIDATION.md).

Android-only updates increment the release revision while keeping the verified
desktop version. [Upstream pin](upstream.json) · [Release notes](CHANGELOG.md)

## Build and contribute

Use JDK 17 or newer, Android SDK 37 and the bundled Gradle wrapper:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Add `-PtokenMonitorPreview=true` for a separate preview installation that leaves
the release app's pairing untouched.

[Development guide](docs/DEVELOPMENT.md) · [Contributing](CONTRIBUTING.md)

## Documentation

| Using it | Understanding it | Maintaining it |
| --- | --- | --- |
| [Installation](docs/INSTALL.md) | [Architecture](docs/ARCHITECTURE.md) | [Development](docs/DEVELOPMENT.md) |
| [Pairing](docs/PAIRING.md) | [Hub protocol](docs/PROTOCOL.md) | [Validation](docs/VALIDATION.md) |
| [Widgets](docs/WIDGETS.md) | [Desktop parity](docs/DESKTOP_PARITY.md) | [Releasing](docs/RELEASING.md) |
| [Privacy](docs/SECURITY.md) | [Widget design](docs/WIDGET_DESIGN.md) | [Following upstream](docs/UPSTREAM_SYNC.md) |

I maintain this project independently of the upstream Token Monitor maintainers
and the services whose marks appear in the app.
[MIT License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md).

<p align="center">
  Made with ❤️ by <a href="https://github.com/The-Minion-oOo"><b>The_Minion_oOo</b></a><br>
  <sub>...: Thanks to Codex and Claude :...</sub>
</p>
