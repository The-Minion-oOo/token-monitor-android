<p align="center">
  <img src="docs/images/app-icon.png" alt="Token Monitor app icon" width="96" height="96">
</p>

<h1 align="center">Token Monitor for Android</h1>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases/latest">Download APK</a> ·
  <a href="docs/PAIRING.md">Pair with your desktop</a> ·
  <a href="docs/WIDGETS.md">Widgets</a> ·
  <a href="CHANGELOG.md">What changed</a>
</p>

<p align="center"><a href="README.zh-CN.md">简体中文</a> · <a href="docs/LANGUAGES.md">Languages / भाषाएँ / ભાષાઓ / భాషలు</a></p>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/actions/workflows/android.yml"><img alt="Android checks" src="https://github.com/The-Minion-oOo/token-monitor-android/actions/workflows/android.yml/badge.svg?branch=main"></a>
  <img alt="Android 8 or newer" src="https://img.shields.io/badge/Android-8%2B-6fa79b?style=flat-square&logo=android&logoColor=10221c">
  <img alt="Desktop baseline v0.107.0" src="https://img.shields.io/badge/Desktop-v0.107.0-73bdf5?style=flat-square">
  <img alt="Kotlin and Compose" src="https://img.shields.io/badge/Kotlin-Compose-ff9c72?style=flat-square&logo=kotlin&logoColor=white">
  <a href="LICENSE"><img alt="MIT license" src="https://img.shields.io/badge/license-MIT-b39cff?style=flat-square"></a>
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases"><img alt="Public release asset downloads (dated snapshot)" src="docs/images/downloads-badge.svg"></a>
</p>

<p>
  <a href="docs/images/hero-light.png#gh-light-mode-only"><img src="docs/images/hero-light.png" alt="Your desktop usage. In your pocket. Totals, account limits, models and trends from the Token Monitor Hub, shown in the Android app with synthetic data." width="100%"></a><a href="docs/images/hero-dark.png#gh-dark-mode-only"><img src="docs/images/hero-dark.png" alt="Your desktop usage. In your pocket. Totals, account limits, models and trends from the Token Monitor Hub, shown in the Android app with synthetic data." width="100%"></a>
</p>

## The desktop dashboard, made mobile

**New in v0.107.0 r1:** Antigravity can show the plan name reported by the Hub, such as Starter Quota.
Today and Month continue to show session and project usage from updated headless agents.
[Release notes](docs/releases/android-v0.107.0-r1.md).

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

<table>
  <tr>
    <td align="center" valign="top" width="33%"><a href="docs/images/home.png"><img src="docs/images/framed-home.png" alt="Home dashboard with totals, limits, tools, devices and models" width="100%"></a><br><b>Command center</b><br>Totals, limits, tools, devices, models</td>
    <td align="center" valign="top" width="33%"><a href="docs/images/filtered-models.png"><img src="docs/images/framed-filtered-models.png" alt="Models filtered to Codex after tapping it in the tools list" width="100%"></a><br><b>Tap a tool</b><br>See the models behind it</td>
    <td align="center" valign="top" width="33%"><a href="docs/images/trends.png"><img src="docs/images/framed-trends.png" alt="Usage overview cards and an activity heatmap with a selected day" width="100%"></a><br><b>Find the busy days</b><br>Cards, heatmap, daily series</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><a href="docs/images/devices.png"><img src="docs/images/framed-devices.png" alt="Usage grouped by two made-up desktop devices" width="100%"></a><br><b>Every desktop</b><br>What each machine contributes</td>
    <td align="center" valign="top" width="33%"><a href="docs/images/projects.png"><img src="docs/images/framed-projects.png" alt="Searchable project usage with token and cost totals" width="100%"></a><br><b>Projects and sessions</b><br>Searchable, without transcripts</td>
    <td align="center" valign="top" width="33%"><a href="docs/images/settings.png"><img src="docs/images/framed-settings.png" alt="Appearance, dashboard, widget and connection settings" width="100%"></a><br><b>Make it yours</b><br>Themes, text size, motion, views</td>
  </tr>
</table>

> Every image is a capture of the Android app using made-up accounts, devices,
> projects, and usage. Capture instructions are in the [development guide](docs/DEVELOPMENT.md#showcase-captures).

## One fixed card, four focused pages

<table>
  <tr>
    <td align="center" valign="top" width="50%"><a href="docs/images/widget-pages-overview.png"><img src="docs/images/widget-pages-overview.png" alt="Pages widget Overview with tokens, cost, recent activity and tool share" width="100%"></a><br><b>Overview</b><br>Totals, cost, activity and tool share</td>
    <td align="center" valign="top" width="50%"><a href="docs/images/widget-pages-limits.png"><img src="docs/images/widget-pages-limits.png" alt="Pages widget Limits with account windows and reset times" width="100%"></a><br><b>Limits</b><br>Account windows and reset times</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="50%"><a href="docs/images/widget-pages-breakdown.png"><img src="docs/images/widget-pages-breakdown.png" alt="Pages widget Breakdown with tools and models" width="100%"></a><br><b>Breakdown</b><br>Leading tools and models</td>
    <td align="center" valign="top" width="50%"><a href="docs/images/widget-pages-activity.png"><img src="docs/images/widget-pages-activity.png" alt="Pages widget Activity with seven-day chart and thirteen-week heatmap" width="100%"></a><br><b>Activity</b><br>Daily chart and activity heatmap</td>
  </tr>
</table>

**Token Monitor · Pages** has four manually selected pages in one fixed
composition. Tap the left or right edge to switch pages; page changes stay local.
It requests a wide 4×2 placement and fits the same layout into the space provided
by your launcher.

The picker also includes **Token Monitor · Usage**, a responsive summary widget
that reflows as you resize it. Both widgets follow the app's theme.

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

Choose **Try sample data** on the welcome screen to explore a week of example
usage before pairing. Tap a tool in **Tools** to see its share of known estimated
cost, its reported token breakdown, and the costs attributed to its models for
Day, Month, and Total. Rolling ranges show reported tool spending and explain
when model detail is missing.

Open **Weekly usage report** in Trends to preview a PNG
of the last seven days and share it through Android. The report shows aggregate
usage, estimated cost and history coverage. It labels sample and saved readings
and groups unrecognized tool labels under unattributed usage.

In **Trends → Overview**, compare your current and longest recorded activity
streaks. A day with no recorded activity breaks the streak.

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
Already installed? Use **Settings → App updates**.

### Tailscale setup

1. Install [Tailscale](https://tailscale.com/) on the desktop and phone, and sign
   both into the same tailnet.
2. In desktop Token Monitor, open **Settings → Multi-device Sync** and choose
   **Host hub on this device**. Keep Token Monitor running.
3. Copy the desktop's Tailscale address (`100.x`) and Hub secret into Android,
   then tap **Connect**.

### Home Wi-Fi setup

1. Connect the desktop and phone to the same home network. In desktop Token
   Monitor, enable **Host hub on this device** under **Settings → Multi-device Sync**.
2. For a home-only connection, enable **Use Wi-Fi as the main Hub address** in
   Android, enter the desktop's private address and Hub secret, then tap **Connect**.
3. Already paired through Tailscale? Add a **Home Wi-Fi URL** instead. Tap **Find**,
   then **Test and save home address** to keep it as an optional fallback.

Allow Android's local-network permission if prompted. The home route is for your
private network; use Tailscale or an HTTPS Hub when away.

### Internet HTTPS setup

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

### QR pairing

On Android, use **Scan QR code** or **Choose QR image** in first-time setup or
**Saved Hubs → Add Hub**. Camera permission is optional and requested only when
you choose to scan. The camera runs while the in-app scanner is open in the
foreground. The scanner closes after reading a pairing code, and no frames are
saved or uploaded. The image picker remains available if you decline camera
permission or your phone has no camera.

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
| Current release | [Android v0.107.0 r1](https://github.com/The-Minion-oOo/token-monitor-android/releases/tag/android-v0.107.0-r1) (`1070001`) |
| Desktop baseline | [Token Monitor v0.107.0](https://github.com/Javis603/token-monitor/releases/tag/v0.107.0) |
| Minimum Android version | Android 8.0 |

I checked the released Node and Worker Hubs and upgraded in place from
v0.106.0 r1 on an Android 8 emulator. [Validation](docs/VALIDATION.md).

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
