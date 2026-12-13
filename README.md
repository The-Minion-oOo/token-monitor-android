<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-banner-dark.png">
    <img src="docs/images/readme-banner-light.png" alt="Token Monitor for Android. Your desktop usage, in your pocket: Home, Trends and Limits screens and the Pages widget, shown with made-up data." width="100%">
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
  <img alt="Desktop baseline v0.109.0" src="https://img.shields.io/badge/Desktop-v0.109.0-2d7a66?style=flat-square&labelColor=1b2733">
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
> **New in v0.109.0 r2:** Clearer selections and quota meters, larger floating controls, and better guidance when Home is loading or the Hub needs attention.
> Settings has a desktop-style layout and an optional JetBrains Mono font. Home has a smoother trend, lists have more room, and the Usage widget Overview adds a seven-day chart.
> [Release notes](docs/releases/android-v0.109.0-r2.md).

## The desktop dashboard, made mobile

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-screens-dark.png">
  <img src="docs/images/readme-screens-light.png" alt="Five app screens with made-up data: Home with totals and limits, a tool's spending and models, Trends with streaks and the activity heatmap, Limits, and Projects." width="100%">
</picture>

**Also included:** smaller live updates through the released v4 Hub stream,
session reasoning effort and personal Volcengine quotas. Muse and Ollama
accounts, the twelve languages, payments, currencies, display controls and
diagnostics remain available. [Feature coverage](docs/DESKTOP_PARITY.md).

**Read it your way:** English · 简体中文 · 繁體中文 · 한국어 · 日本語 · Português
(Brasil) · Español · हिन्दी · ગુજરાતી · বাংলা · தமிழ் · తెలుగు.
[Language settings and introductions](docs/LANGUAGES.md).

<details>
<summary>See the app in Chinese and Telugu</summary>

<table><tr>
  <td width="50%"><img src="docs/images/widget-language-zh-CN.png" alt="The Pages widget with Simplified Chinese labels and synthetic showcase data" width="100%"></td>
  <td width="50%"><img src="docs/images/widget-language-te.png" alt="The Pages widget with Telugu labels and synthetic showcase data" width="100%"></td>
</tr></table>

These are captures of the production Pages renderer using made-up data. The
language changes the labels within the same card; reported tool names stay as
supplied by the Hub.

</details>

### More useful details, with the desktop still doing the work

- **Know what you paid:** distinguish subscriptions from top-ups, inspect dated
  payments and see the next renewal or coverage end.
- **Understand the quota:** see reported reset credits, expiry and grant
  eligibility, plus detailed provider token summaries.
- **Keep the useful rows:** pin favourite tools, reorder or hide them, and choose
  which quota windows and provider details appear.
- **Read costs in your currency:** use a saved automatic or manual exchange rate;
  provider balances and recorded payments keep their original currency.
- **See recent output:** optional aggregate and per-model speed or token burn,
  using existing updates and clearing idle samples. Session-average speed stays
  separate.
- **Share less when troubleshooting:** preview an allowlisted diagnostic report
  before copying or sharing it. Addresses, secrets and conversation text stay out.

Tap a tool in **Tools** to see its share of known estimated
cost, its reported token breakdown, and the costs attributed to its models for
Day, Month, and Total. Rolling ranges show reported tool spending and explain
when model detail is missing.

Open **Weekly usage report** in Trends to preview a PNG
of the last seven days and share it through Android. The report shows aggregate
usage, estimated cost and history coverage. It labels sample and saved readings
and groups unrecognized tool labels under unattributed usage.

In **Trends → Overview**, compare your current and longest recorded activity
streaks. A day with no recorded activity breaks the streak.

> Every image is a capture of the Android app using made-up accounts, devices,
> projects, and usage. Dark mode shows the Default theme and light mode shows
> Porcelain. Capture instructions are in the [development guide](docs/DEVELOPMENT.md#showcase-captures).

## Widgets that keep up

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-widgets-dark.png">
  <img src="docs/images/readme-widgets-light.png" alt="The Pages widget's four pages with made-up data: Overview with totals and tool share, Limits with account windows and resets, Breakdown with tools and models, and Activity with a seven-day chart and heatmap." width="100%">
</picture>

**Token Monitor · Pages** has four manually selected pages in one fixed
composition. Tap the left or right edge to switch pages; page changes stay local.
It requests a wide 4×2 placement and fits the same layout into the space provided
by your launcher.

The picker also includes **Token Monitor · Usage**, a responsive summary widget
that reflows as you resize it. Both widgets follow the app's theme.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-themes-dark.png">
  <img src="docs/images/readme-themes-light.png" alt="The Pages widget Overview in the Default, Obsidian and Porcelain themes." width="100%">
</picture>

### Keep widgets current without opening the app

- **Refresh** fetches one update.
- **Live** checks stats every 30 seconds for up to one hour, with a Stop control
  on the widget and its notification. Supported unlocked Samsung phones on
  Android 17 or newer can show a status-bar chip. The lock screen uses the
  ordinary notification.
- **Background refresh** optionally checks every 30 or 60 minutes. It starts
  **Off**, with **Wi-Fi only** on. The job has no progress notification. Android may delay
  runs while the phone sleeps.

Choose background refresh under **Settings → Home-screen widget**. Failed reads
keep the last snapshot and mark it stale; changing pages never starts a fetch.

[Widget guide](docs/WIDGETS.md) · [Background refresh and data use](docs/WIDGETS.md#background-refresh)

## Get started

Your desktop usage, wherever you check it. Choose how your phone reaches the
[Token Monitor](https://github.com/Javis603/token-monitor) Hub:

<table>
  <tr>
    <td align="center" valign="top" width="33%"><b>Tailscale</b><br>At home and away, over your private network.<br><b>Recommended</b><br><a href="#tailscale-setup"><kbd>Set up Tailscale</kbd></a></td>
    <td align="center" valign="top" width="33%"><b>Home Wi-Fi</b><br>A direct connection on your home network.<br>Optional · home only<br><a href="#home-wi-fi-setup"><kbd>Set up home Wi-Fi</kbd></a></td>
    <td align="center" valign="top" width="33%"><b>Internet (HTTPS)</b><br>Reach an existing HTTPS Hub without Tailscale.<br>Optional · off by default<br><a href="#internet-https-setup"><kbd>Set up HTTPS</kbd></a></td>
  </tr>
</table>

**Install first:** on Android 8 or newer, download the signed APK from
[Releases](https://github.com/The-Minion-oOo/token-monitor-android/releases/latest).
Already installed? Use **Settings → App updates**. Not ready to pair? Choose
**Try sample data** on the welcome screen to explore a week of example usage.

<a id="tailscale-setup"></a>
<details>
<summary><b>Tailscale setup</b></summary>

1. Install [Tailscale](https://tailscale.com/) on the desktop and phone, and sign
   both into the same tailnet.
2. In desktop Token Monitor, open **Settings → Multi-device Sync** and choose
   **Host hub on this device**. Keep Token Monitor running.
3. Copy the desktop's Tailscale address (`100.x`) and Hub secret into Android,
   then tap **Connect**.

</details>

<a id="home-wi-fi-setup"></a>
<details>
<summary><b>Home Wi-Fi setup</b></summary>

1. Connect the desktop and phone to the same home network. In desktop Token
   Monitor, enable **Host hub on this device** under **Settings → Multi-device Sync**.
2. For a home-only connection, enable **Use Wi-Fi as the main Hub address** in
   Android, enter the desktop's private address and Hub secret, then tap **Connect**.
3. Already paired through Tailscale? Add a **Home Wi-Fi URL** instead. Tap **Find**,
   then **Test and save home address** to keep it as an optional fallback.

Allow Android's local-network permission if prompted. The home route is for your
private network; use Tailscale or an HTTPS Hub when away.

</details>

<a id="internet-https-setup"></a>
<details>
<summary><b>Internet HTTPS setup</b></summary>

For a setup without Tailscale, follow [Cloudflare Hub: desktop to Android](docs/CLOUDFLARE_HUB.md)
to deploy the free-plan Hub, connect each Windows or Mac desktop, then pair Android.

1. Set up a Hub separately: the desktop project's Cloudflare Worker Hub, or a Node
   Hub behind an HTTPS reverse proxy with a valid certificate.
2. In Android connection settings, enable **Allow an internet Hub over HTTPS**.
   This separate permission starts **off**.
3. Enter the public DNS name, such as `https://hub.example.com`, and Hub secret,
   then tap **Connect**. A bare name gains HTTPS and defaults to port 443.

The switch does not expose your computer, open a port or deploy a Hub. A Worker
uses outbound desktop connections; a public reverse proxy deliberately exposes
its Hub. Use a long random secret: it can also change Hub data. If the phone is
lost, change that secret on the Hub and every connected desktop.

</details>

[Installation and updates](docs/INSTALL.md) · [Pairing and connection options](docs/PAIRING.md)

## What it shows

| View | Content |
| --- | --- |
| Home | Token and cost totals, account limits, tools, models, devices and recent sessions |
| History and trends | Day, week, month and custom ranges; activity heatmaps and charts by tool or model |
| Projects and sessions | Searchable usage, running sessions and available context, speed and cache details |
| Accounts and services | Provider allowances, reported spend and wallet balances, subscriptions and service status |
| Appearance | Default, Obsidian and Porcelain themes, desktop theme codes, text size and motion controls |
| Dashboard layout | Reorderable views and Home modules, tool filters and adjustable row counts |

Missing prices remain explicit rather than silently becoming zero. Details
appear only when the desktop Hub provides them; the app does not collect usage
or read prompt and response bodies itself.

[Desktop feature coverage](docs/DESKTOP_PARITY.md)

## Connection and privacy

```mermaid
flowchart LR
    H[Token Monitor Hub] -->|Tailscale recommended| A[Android dashboard and widgets]
    H -->|Optional home Wi-Fi or internet HTTPS| A
```

- The app reads Hub data; it cannot change desktop settings, usage or files.
- Hub secrets use an Android Keystore-backed store and are excluded from backups.
- Home Wi-Fi and internet HTTPS access are separate opt-ins. Internet Hubs require
  a public DNS name and HTTPS.
- No ads or analytics. Background widget refresh starts Off; dashboard streaming
  ends when it is no longer visible unless an explicit widget Live session is active.
- App update checks are manual. Downloaded APKs are verified before Android asks
  to install them; there is no silent installation.

Session titles are shared only with desktop and device consent and never appear
on widgets. Turning off **Show session titles** hides received titles on the
phone; it does not erase the local snapshot cache or change desktop consent.

[Privacy and security](docs/SECURITY.md) · [Report a concern](SECURITY.md)

## Compatibility and validation

| | |
| --- | --- |
| Current release | [Android v0.109.0 r2](https://github.com/The-Minion-oOo/token-monitor-android/releases/tag/android-v0.109.0-r2) (`1090002`) |
| Desktop baseline | [Token Monitor v0.109.0](https://github.com/Javis603/token-monitor/releases/tag/v0.109.0) |
| Minimum Android version | Android 8.0 |

I checked the released Node and Worker Hubs and upgraded in place from
v0.108.0 r1 on an Android 8 emulator. [Validation](docs/VALIDATION.md).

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
