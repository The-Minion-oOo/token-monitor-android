# Development guide

Read [Architecture](ARCHITECTURE.md) before changing runtime behavior and
[Hub protocol compatibility](PROTOCOL.md) before changing network models.

## Toolchain

| Requirement | Version |
| --- | --- |
| JDK | 17 or newer |
| Android SDK | Platform 37.1 (`platforms;android-37.1`) and current build tools |
| Gradle | Wrapper included in the repository |
| Node.js | 22.19.0 or newer for fixture, contract, and release tools |
| Emulator | API 36 Google APIs image recommended |

`local.properties` must point to the Android SDK and is ignored by Git.

Install the Node tooling dependencies once with `npm ci --prefix tools`. The
image tools use Sharp and font tooling; the released-Hub contract harness uses
the Undici version pinned in `tools/package-lock.json` to load the New API
collector from the pinned desktop source.
The Node and Worker contract checks verify that source with the updated tooling
dependency. Its network responses are stubbed; it never contacts a vendor account.

## Common commands

Run these from the repository root. Use `./gradlew` instead of
`.\gradlew.bat` on macOS or Linux.

```powershell
# Unit tests, lint, and debug APK
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Emulator interaction suite
.\gradlew.bat :app:connectedDebugAndroidTest -PtokenMonitorPreview=true

# One JVM test class
.\gradlew.bat :app:testDebugUnitTest --tests "*HubDiscoveryTest*"

# Documentation links, release metadata, and tooling regressions
node tools/check-docs.mjs
node tools/check-release.mjs
node --test tools/tests/*.test.mjs
```

Debug output is written to `app/build/outputs/apk/debug/`. Lint reports are in
`app/build/reports/`.

## Preview package

Debug and release APKs use different signing keys. Build the isolated preview
package when a release is already installed:

```powershell
.\gradlew.bat :app:assembleDebug -PtokenMonitorPreview=true
```

It installs as `io.github.theminionooo.tokenmonitor.preview` and has separate
pairing and preferences. Never use the preview flag for a release.

## Fixture Hub

The local fixture serves the sanitized version selected by `upstream.json` on
port 17321 with the secret `fixture-secret`:

```powershell
node tools/fixture-hub.mjs
```

An Android emulator reaches the host at `http://10.0.2.2:17321`. Enable the
private Wi-Fi option in the app for this address.

### Showcase captures

README images use a richer made-up dataset:

```powershell
$env:TOKEN_MONITOR_SHOWCASE = "1"
$env:TOKEN_MONITOR_FIXTURE_PORT = "17322"
node tools/fixture-hub.mjs
```

Pair the preview app with `http://10.0.2.2:17322` and secret `showcase`. Capture
the rendered app or widget; do not assemble screens from design mockups. The
source dataset is `tools/showcase-data.mjs` and the image compositor is
`tools/build-showcase.mjs`. Unset both environment variables afterwards.

For the Pages widget, capture Overview, Limits, Breakdown, and Activity at the
same launcher allocation. Keep all four production renders together in README
marketing so typography, card geometry, navigation controls, and empty-space
handling can be compared directly.

`tools/capture-showcase.ps1` builds the preview package, runs the showcase tests
on the emulator and pulls the captures into `docs/images/`. It captures the app
screens in the Default theme and again in Porcelain, which adds a `-porcelain`
suffix; pass `-Themes default` to skip the light set. Use an emulator with a
density of 480 dpi so each screen is 1179 pixels wide. Then run
`node tools/build-readme-showcase.mjs` to rebuild the README banner, screen strip,
widget and theme boards and buttons. Each has a `-dark` and `-light` version that
the README shows with `<picture>`. It and
`tools/subset-fonts.mjs` are helper scripts that assume Windows PowerShell and a
default Android Studio install. The capture script finds `adb` on `PATH` or under
`%LOCALAPPDATA%\Android\Sdk`; the font script reads Android Studio's bundled
JetBrains Mono from its default folder unless you pass another one. Adjust the
paths if your setup differs.

Never put a real Hub secret, address, account, device, project, or usage response
in a fixture or screenshot.

## Tests

The r2 release adds payment/top-up, reset-credit/grant, provider token summary,
local item controls, currency, diagnostic redaction and matched live-rate tests.
The pinned released-source harness also emits `parity-stats.json` and
`parity-subscriptions.json`; Android parses those actual normalized responses.
Use `TOKEN_MONITOR_CONTRACT_DIR=app/build/hub-contract` when running all JVM
tests so the contract tests are not skipped.

Use the terms in [the glossary](GLOSSARY.md) for new or changed strings.
Run `node tools/check-locales.mjs` after changing resources. It checks all twelve
packs for complete keys, matching format placeholders and unresolved markers.
Keep proper names and sample-only resources marked non-translatable. Do not use
translated labels as saved keys. The language interaction test captures the
production Home screen, Large responsive widget and all four Pages widget renders
for every language, using synthetic showcase data. It also writes
`files/locale-widget-labels.tsv` in the test app's private storage with resource,
reference-TextView and rendered-widget code points. The responsive Limits label
must match an independent TextView using the same style. The reference must
preserve the resource exactly or append a single non-breaking space, as observed
with Indic text on some devices; other changes still fail. Do not broadly trim
or normalize the label to make an assertion pass.
Review narrow layouts and platform font fallback;
native-speaker wording review remains a separate contribution.

The interaction suite expects **203 tests** per emulator. The report checker
expects one emulator report per directory in CI. When running two local emulators
together, call its exported `verifyInstrumentationReport` for each XML report.

The security regressions include a 10,000-level nested stream followed by a
valid reconnect, repeated snapshot-then-disconnect streams with increasing
backoff, and a successful periodic refresh while its cache write is blocked.
Unit tests cover proxy routing, Tailscale link detection, failed private DNS,
IPv6 scope, received-size/depth limits, early job admission, deadlines and the
exchange-rate User-Agent. The private fixture data contains no real accounts.

JVM tests cover protocol parsing, private-address rules, endpoint failover,
stream recovery, ordered cache writes, history aggregation, presentation rules,
and preferences. Versioned Hub fixtures live under
`app/src/test/resources/protocol/`. The v0.80.0 set covers all five read
endpoints, a complete stream frame, and a freshness-only frame. The v0.69.0
fixtures retain session relationships and activity, the v0.68.0
fixtures retain unpriced counts and Dots provenance, and the v0.67.0
fixtures retain MiMo Console and Membership identities, native-currency
balances/spend and additive shared-settings revisions. Earlier fixtures retain MiniMax Code,
title-free sessions, pricing, counters, cache components and prompt-cache estimates.
Earlier sets retain fx, Muse, Grok, Cursor Auto and ZCode/OpenCode regressions.

The v0.68.0 fixtures add explicit unpriced counts on current and historical
usage, tool/model attribution and observed-only Dots sessions. Regression tests
cover freshness retention, live-day replacement, rolling ranges, tool filters
and legacy zero-cost display. The released-source harness checks these fields
against the actual Hub, including exclusion of private local-session keys.

The v0.69.0 fixtures add synthetic sessions for a Codex parent with a subagent,
a background review and a continuation file, a T3 Code thread shared by a Claude
Code and a Codex session, Codex question waiting, a Claude Code live-activity
observation and Cursor Grok Bot records. Parser tests check each field, malformed
shapes and the defaults on every earlier fixture. The released-source harness
ingests similar shapes into the pinned Hub, asserts which fields it keeps, and
confirms that question and activity text never reaches the response; the
Android contract test then parses those responses.

The retained v0.70.0 fixtures keep those sessions and add a synthetic CatPaw session with
unpriced usage and a MiniMax pay-as-you-go balance in yuan. Parser tests read both
on every surface, through the stream and freshness frames, and check zero,
negative and missing balances, a Token Plan account, and that earlier fixtures
have neither. The harness generates the balance windows with the released
MiniMax code and a stubbed response, so nothing leaves the process, and
confirms that zero and negative balances and the CatPaw client survive the Hub
and that no key reaches the response.

The v0.71.0 fixtures add Goose usage, separate Notion Business/Enterprise
allowances, rolling and monthly windows, and WorkBuddy accounts with different
sign-in states. The released-source check runs Notion's normalizer with stubbed
responses and checks that cookies, raw user/workspace IDs and workspace names
do not enter Hub responses. The presentation check captures Goose and the new
allowances using synthetic data.

The v0.72.0 fixtures add Cursor included-usage windows, a separate prepaid
balance, and raw counters for a conversation with continuations and a subagent.
The released-source harness runs Cursor's normalizer with synthetic probes,
including legacy plans, monthly usage, unknown weekly resets and omitted
zero/negative prepaid amounts. Group tests check weighted ratios, untimed
output, large counters, the combined message count and latest member time.
The presentation test captures Limits, collapsed and expanded Sessions, and
the Home session summary.

The v0.73.0 fixtures retain mixed timed/untimed session output, explicit zero
timed output, an Oh My Pi title card, canonical Claude/Goose usage and corrected
Cursor percentages. The released-source harness also runs Cursor's actual probe
against fake HTTP responses and extracts matched timing from synthetic Tokscale
rows. It checks current-period precedence, explicit zero, weekly unknown and
monthly fallback, timed reasoning, and complete zero corrections. The native
test captures Sessions, expanded members, Home and Limits.

Instrumentation tests use the preview package to exercise navigation, dialogs,
widgets, storage, and lifecycle behavior. Run them on an API 36 emulator before
opening a pull request for a UI or lifecycle change. Visual changes also need a
native screenshot at the affected phone or launcher size.

The v0.80.0 fixtures cover Muse quotas from distinct devices, Ollama API/Cookie
credits, zero/negative balances, monthly spend and legacy quotas, plus separate
and deduplicated Claude accounts. The contract runs released collectors with
injected fake responses and a fake Muse process, then sends their results
through both actual Hub implementations. Focused fixtures retain the limits
envelope without duplicating unrelated usage. Native checks exercise the
rendered money values, plan/source labels and account rows.

The v0.79.0 fixtures add OmO Native alongside Pi and Oh My Pi, with reasoning
already included in output. The released OpenCode collector runs against fake
Console responses before its output passes through the actual Hub. Cases cover
Go session, weekly and billing quotas, Zen balances, absent windows and reset
times, real zero and negative balances, and an independently failing source.
Native tests check tool selection and rendered quota/balance wording.

The v0.78.0 fixtures add ZCode parent, child, workflow, fork and side-chat
sessions with title sharing off, on and revoked. The released-source harness
joins synthetic SQLite metadata before sending it through the real Hub. Native
tests expand the child rows and check local title hiding and Hub revocation.
No real CLI database or vendor account is opened.

The retained v0.77.0 fixtures add synthetic endpoint, stream, New API spend, Cline identity
and unknown Cursor responses from the pinned Hub. The retained v0.76.0 fixtures
cover complete, partial and legacy project model maps; Antigravity parent
links and separate Argon/unknown/exhausted quota windows; Grok disjoint reasoning;
Grok Bot recency; and classified zeros after repeated history aggregation.
Native tests switch project shares, change and reload a Home count, verify the
rendered list limit, and capture quota wording. Home keeps running/waiting
session overflow even when a smaller count is selected.

Current coverage and physical-device limits are recorded in
[Validation](VALIDATION.md).

### Released Hub contract

The fixture server is useful for repeatable UI checks, but cannot detect a
mistake shared by the Android parser and its hand-written fixtures.
`tools/check-hub-contract.mjs` exercises the actual desktop Hub at the released
commit pinned in `upstream.json`. Review that source before running it:

```powershell
$desktopSource = 'C:\path\to\token-monitor'
$upstream = Get-Content upstream.json -Raw | ConvertFrom-Json
node tools/check-hub-contract.mjs --upstream-repo $desktopSource --approved-commit $upstream.commit
$env:TOKEN_MONITOR_CONTRACT_DIR = (Resolve-Path app/build/hub-contract).Path
try {
    .\gradlew.bat :app:testDebugUnitTest --tests '*ReleasedHubContractTest*'
} finally {
    Remove-Item Env:TOKEN_MONITOR_CONTRACT_DIR
}
```

The harness exports committed Hub/shared files into a temporary directory,
starts a loopback Hub with synthetic records, and checks authentication, all
five read endpoints, snapshot delivery, freshness, changed statistics,
session links and activity, CatPaw usage and MiniMax pay-as-you-go balances. It does not use the desktop working tree, collectors, saved pairing, or real data.
Responses are written to `app/build/hub-contract/`; the temporary Hub is stopped
and its source/data directory removed afterwards.

`ReleasedHubContractTest` feeds those responses through the Android parser and
stream reducer. Gradle tracks the supplied directory as a test input. Without
`TOKEN_MONITOR_CONTRACT_DIR`, those tests are skipped; the versioned fixture
tests still run normally. The contract workflow supplies it explicitly.

### Samsung Live chip investigation

I traced the missing chip to Samsung's separate Now bar allowlist. The released
APK posted the Android flag on my phone but drew an ordinary notification icon.
The `mIsPromotion` field in the notification-service dump is unrelated content
classification; it is not a Live chip verdict. I use actual captures and the
SystemUI ongoing-activity state to verify display.

The initial reference was the
[IslandCheck implementation at 2dd30fb](https://github.com/tigerduck-app/android-dynamic-island-test/blob/2dd30fb8b6e04675282a0f1e801bcfa87ad29cf2/app/src/main/java/com/test/island/dynamic/android/MainActivity.kt).
Its author reports successful phone checks and explains Samsung's eligibility
path. On my phone, its two-field approach showed a chip but Samsung replaced the
expanded heading with "Gemini Intelligence". I inspected the phone's framework
and SystemUI notification code to confirm that behaviour before replacing it.

`WidgetLiveNotification.kt` supplies the native Samsung card on unlocked Android 17+ phones,
including the existing status, app identity, deadline and Stop action. Public
Builder methods render the standard notification views before adding vendor
fields, preserving the correct name in fallback views. The Samsung path does not
rely on Android's promoted flag. Other devices and earlier Samsung versions keep
the standard Android path. No reflection, privileged permission, developer setting
or package impersonation is used. Samsung also substitutes its assistant icon
when its lock-screen automation card is tapped. The card is therefore limited to
an awake, unlocked phone. Screen-off posts the ordinary notification immediately;
unlock restores eligibility within the same session. These events do not read the
Hub or extend the deadline. The Samsung fields remain undocumented.

Three native tests cover card fields, inflated app identity and Stop controls,
non-Samsung fallback, blocked promotion, unsupported versions and Refresh.
The settings test changes the emulator's actual promotion app-op, restores its
previous value, and checks both Low and minimized notification channels.
On emulators it also sleeps and wakes the device, checking that the Samsung card
is withheld while asleep and eligible again after unlock. It never tries to
dismiss a secure phone's keyguard.
The existing Live integration test now sends the notification's actual Stop
action and checks that both the notification and session end. Emulator assertions
can verify fields and Android eligibility; they cannot verify Samsung's display.

The phone comparison uses a separate preview package and preserves the published
app. I checked the actual chip, app identity, notification permission and promotion
opt-outs, the lock-screen fallback, and Stop from both surfaces. The three focused
native cases also pass on my phone. The card displays a compact summary; the ordinary
notification retains full details. I keep #146 open for the remaining model-alias
and reconnect phone checks. Automatic one-hour expiry and battery use require
longer observation than this chip check.

### First dashboard refresh timings

Build a local diagnostic copy with timing enabled explicitly:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PtokenMonitorPreview=true -PtokenMonitorHubTiming=true
```

The option is off by default in both debug and release builds. It does not add
requests, change update frequency or relax route checks. `HubTiming` log entries
contain only fixed stage/endpoint labels, a process-local request counter,
monotonic durations, status codes, response-byte counts and outcome categories.
They cannot contain an address, secret, account, response body or raw error
message. Logging stops after 512 entries per process. Do not upload phone traces
or raw application logs to a public issue.

The stages distinguish candidate/route admission, waiting for response headers,
reading each body, the whole initial snapshot, cache/snapshot decode, state
publication and stream opening. Header timing includes the
client's connection setup and server wait; it is not a separate DNS/TCP/TLS
breakdown. State publication is not a measurement of when a frame reached the
physical display.
Nested request/snapshot timings include the diagnostic logging overhead.

The same option also records Activity create/resume/pause, dashboard ownership,
and `health_budget` decisions with the selected connection milliseconds,
first-dashboard-attempt flag, physical LAN and Tailscale VPN presence, first
candidate flag, plain-HTTP flag and remaining eligible Home candidate flag.
These reuse the facts captured for route selection; they add no network probe.
The selected budget is logged before the health request and grouped by `run`
and `attempt`. A remaining Home candidate alone does not enable the shorter
budget: all of the policy's other conditions must also hold.

Lifecycle timings include work start/stop/end, selected route kind, Android
network-change callbacks, failed attempts and retry waits. `run` is a process-local connection-run counter,
shared by its request, snapshot, decode, publication and stream-open entries;
Activity and cache entries can use zero. Route kinds are fixed labels such as
`tailscale`, `home` and `internet_https`, never an address. Reasons are fixed
labels too. The run counter is diagnostic only and does not control ownership.

For route selection, failed attempts and retry entries, `attempt` is zero-based.
`retry_scheduled` records the planned backoff in `planned_ms`; `retry_wait`
records the elapsed wait, including a `cancelled` outcome when ownership ends.
The random backoff is sampled once, as in normal builds. A network-change marker
followed by an old run's stop and a new start identifies a connection restart.
`work_stop` marks the cancellation request; `work_end` follows socket cleanup.
These markers share the existing 512-entry budget and do not add background
polling, requests, UI elements or physical-display timing.

`HubStartupTimingTest` uses a synthetic Hub with a delayed history response to
check attribution and the point at which fresh data is published. It also checks
pause/cancellation, rejected health/detail requests and two concurrent reads
after identity verification. Its equal-latency test adds 200 ms per REST read
and records a comparable full-snapshot span. Run that test against both APKs
with the same test APK; `expect_parallel=false` allows the serial baseline.
Keep before/after results separate from phone observations. Synthetic timing logs are
written under the preview app's `files/performance/` directory. Run the API 36/37
emulator checks before using a diagnostic APK on a phone. Restore the regular
signed APK, remove helpers and device traces, and turn debugging off afterward.
Timing a startup does not establish battery savings.

Additional fixture cases delay identity headers and the stats body separately,
return one HTTP 503 before recovery, cancel during retry backoff, and replay
lost/available callbacks through the repository's production restart handler.
That last case tests run cancellation and replacement deterministically; it
does not establish real Tailscale handover behavior. The phone follow-up uses
manual reopens after screen-locked idle, stable Wi-Fi and mobile data as separate
conditions, and network switching as its own case. Retain the first reopening
after idle. Pairing, security checks, update frequency and animations stay intact.

Further cases repeat network changes while snapshot reads are delayed, release
the last dashboard owner, and verify that only a final reopened run publishes.
A stream closed immediately after its headers must reconnect in the same run
without treating the retry as its first dashboard attempt. These cases assert
the new budget markers through the real repository; the local fixture is a Home
route and does not simulate a genuine Tailscale VPN. `HubStartupTimeoutsTest`
separately checks the eligibility matrix, including mobile-only and HTTPS.

#### Phone comparison, 2026-10-30

I compared the serial and bounded-parallel signed diagnostic builds on my phone,
keeping pairing and Wi-Fi unchanged within each route's comparison. Each route
used four blocks in serial/parallel/parallel/serial order. Each block excluded
one post-install warmup, then measured one process restart and two returns from
Home after five seconds, giving six measured openings per build and route.

| Route | Serial initial fetch, median | Bounded parallel, median |
| --- | ---: | ---: |
| Home Wi-Fi | 106 ms | 81 ms |
| Tailscale over Wi-Fi | 125 ms | 84 ms |

All 24 measured openings published fresh data and opened the stream without
request failures. These are initial-fetch timings from a small sample, before
decoding and display; mobile-data and battery comparisons remain unmeasured.
The original intermittent multi-second wait did not recur in that connected
comparison. A later unplugged test captured it (below), recorded in
[#115](https://github.com/The-Minion-oOo/token-monitor-android/issues/115).
The exact public APK was restored without clearing data, the helper was removed,
and debugging was turned off. Wi-Fi and Tailscale were left as selected.

#### Preferred-route startup timeout

An unplugged, screen-locked reopening captured the remaining wait: the first
Tailscale health connection failed after ten seconds, then Home Wi-Fi completed
the fetch in about 0.22 seconds. Lifecycle dispatch and decoding were quick.
The underlying tunnel/stale-connection cause remains unconfirmed in
[#115](https://github.com/The-Minion-oOo/token-monitor-android/issues/115).

`HubStartupTimeouts` selects a two-second TCP connection budget only for the
first dashboard snapshot's first plain-HTTP Tailscale route, with physical LAN
access and an already permitted plain-HTTP Home fallback remaining. Candidate
filtering and network facts come from the same admission read. Every socket
still rechecks the current route and ownership. HTTPS, mobile-only, a lone
route, pairing, widget work and subsequent snapshots/retries keep ten seconds.
The 35-second response/body read timeout is unchanged; two seconds is not an
overall fetch or DNS deadline. No additional health probe or polling is added.
The fallback is not probed in advance; if it cannot answer, the existing retry
path remains necessary.

`HubFailoverDeadlineTest` fills an emulator-local server's accept queue until
new TCP connects stall, then exercises the normal and short connection budgets
with a healthy synthetic fallback. It requires no root or firewall change and
sends no probe outside the emulator. Separate slow-header and slow-stats-body
cases verify that established reads are not cut off at two seconds. Policy unit
tests cover mobile-only, HTTPS, filtered/missing fallback, preferred-route order
and noninitial dashboard work.

I compared matched v0.83 diagnostic builds on my phone after unplugged,
screen-locked idle waits of at least five minutes. Both opened fresh data over
Tailscale: the complete snapshot took 1.12 seconds before the change and
1.14 seconds with it. Each health request succeeded in about 1.07 seconds;
neither run needed Home fallback. These samples check normal operation and do
not verify recovery from the original stalled connection. Mobile-only idle and
battery savings remain unmeasured. I restored the public APK without clearing
pairing, removed helpers and turned debugging off after the comparison.

#### Idle diagnostic checks, 2026-11-05

I checked an updated, signed v0.86.0 diagnostic on my phone after the JVM,
lint/build and API 36/37 startup/failover checks passed. The diagnostic adds
connection-budget context without changing routing, timeouts or update frequency.

| Idle condition | Resume to fresh state publication | Selected health TCP budget |
| --- | ---: | ---: |
| Home Wi-Fi + Tailscale, screen off/unplugged over five minutes | 216 ms | 2 seconds |
| Mobile data + Tailscale, final uninterrupted screen-off span about 7 minutes 49 seconds | 534 ms | 10 seconds |

Both successful openings used Tailscale, with no retry or Home fallback, and I
noticed no delay. Wi-Fi was disabled before and after the mobile sample; the
Wi-Fi controller history had no intervening toggle, and the request's captured
physical-LAN flag was false. The mobile window included an earlier brief screen
wake with two immediately cancelled runs; those did not publish and are retained
separately from the later sustained reopening. This was a longer idle window,
not an exact five-minute comparison with the Wi-Fi sample.

These are individual state-publication timings, not display-frame or battery
measurements. Neither reproduced the original stalled health connection, so
they do not prove the shorter timeout's fallback recovery or explain the tunnel
condition. I subsequently closed the complaint in
[#115](https://github.com/The-Minion-oOo/token-monitor-android/issues/115)
after normal phone use no longer showed the lag. The underlying cause remains
unconfirmed; the investigation can reopen if the symptom returns.
The exact public APK was restored with pairing retained, Wi-Fi restored, the
test helper removed and debugging turned off. No release was published.

### Synthetic performance baseline

`PerformanceBaselineTest` generates statistics around 512 KiB, 1 MiB, and just
under 2 MiB, with 365 history days and 12 months. It records cache hydration,
complete parsing, freshness processing, and each Pages widget's bitmap drawing
time. Run it on the isolated preview package:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PtokenMonitorPreview=true
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w -e class io.github.theminionooo.tokenmonitor.PerformanceBaselineTest io.github.theminionooo.tokenmonitor.preview.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 exec-out run-as io.github.theminionooo.tokenmonitor.preview cat files/performance/performance-baseline.json
```

The first hydration follows a synthetic cache write. It is not a process or
filesystem cold start. Widget timings cover an off-screen software bitmap,
excluding launcher updates and GPU composition. These are diagnostic timings
with no pass/fail threshold; compare the same device and build type. They do
not establish release startup speed, network consumption, or battery life.

## Engineering rules

- Keep Hub access read-only. The separate updater reads only published GitHub
  release metadata and downloads the signed APK when the user asks to install.
- Validate every saved address before sending the bearer secret. Reject redirects.
- Keep secrets out of UI state, logs, fixtures, screenshots, and issue reports.
- Share one repository between the visible dashboard and an explicit widget
  session. Stop it when neither owner needs data.
- Queue cache writes and finish the last save or clear before repository shutdown.
- Treat unknown Hub fields as compatible; add a new fixture directory when the
  verified desktop protocol changes.
- Use `LocalPalette`, shared formatting helpers, and `LocalNow` rather than
  creating parallel presentation rules in a screen.
- Keep motion interaction-driven and honor reduced-motion settings.
- Add dependencies only when the platform or existing libraries cannot provide
  the behavior cleanly.

## Adding features

### Hub fields

Add the field to the tolerant DTO, map it once in `HubProtocolParser`, expose it
through the domain model, add it to the appropriate versioned fixture, and test
the mapping before using it in UI.

### Stream events

Keep delivery semantics in `HubStreamProtocol`. A complete event may pass through
the stable snapshot parser; an incremental event must explicitly whitelist the
fields it can replace and preserve the rest of the last complete snapshot. Add a
fixture and reducer test before wiring the event into `HubRepository`.

### Presentation semantics

Put reusable rules such as session activity windows, context percentages, and
vendor families in small presentation helpers. Test those helpers independently;
screens should render the result rather than re-interpret protocol fields.

### Dashboard views

Add the destination, icon, `DashboardContent` route, and default display option.
Keep screen-specific state in the screen or ViewModel and shared formatting in
the existing presentation helpers.

### Tools and model vendors

Extend `vendorOf`, `originalToolColor`, and `upstreamToolAsset` where an upstream
mark exists. Marks are monochrome vector resources named `upstream_logo_*`.

### Display settings

Add a default to `DisplayOptions`, persistence in `DisplayPreferences`, a
ViewModel pass-through, and the control and collapsed summary in Settings.

## Continuous integration

- **Android checks:** documentation links, release metadata, Node tooling tests,
  JVM tests, lint, and debug assembly on pull requests and pushes to `main`.
- **Android interaction checks:** the full preview suite on API 36 and API 37
  (SDK package `37.0`), with a JUnit report check requiring all 151 distinct tests
  and no failures or skips; and optimized APK install/launch/resume on API 26. Update
  the expected count when adding or removing instrumentation tests. The API 26
  build uses a disposable CI signing key and is not a distributable upgrade.
- **Released Hub contract:** the pinned desktop source and Android parser test
  above, on `main` pushes or explicit dispatch on `main`. It does not execute
  PR-selected upstream code. The workflow's literal source pin must agree with
  `upstream.json`.
- **Upstream release check:** weekly comparison with the desktop release in
  `upstream.json`; opens a review issue for a newer stable release and closes
  older automated reminders already covered by the verified baseline. Manual
  issues and previously closed review decisions are retained.
- **Dependabot:** weekly Gradle and GitHub Actions updates.

Workflow configuration describes intended coverage. Check the actual run and
its commit before recording a pass in [Validation](VALIDATION.md).

Release signing and publishing are documented in [Releasing](RELEASING.md).

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Use the separate preview package; debug and release keys differ. |
| Emulator cannot reach the fixture | Use `10.0.2.2`, not `127.0.0.1`. |
| Gradle cannot find the SDK | Create `local.properties` with `sdk.dir=<Android SDK path>`. |
| Find on Wi-Fi is slow in the emulator | The simulated network can take several seconds. |
| A desktop address starts with `169.254` | Use the `100.x` address shown by Tailscale instead. |

Android permits only one active UiAutomation connection. Close any other
UI-automation or inspection tool before running instrumentation tests.

## Internet HTTPS candidate checks

The released-Hub contract command also checks the pinned Cloudflare Worker in
memory and writes responses under `app/build/hub-contract/worker`. No deployed
Hub is contacted. Supply `TOKEN_MONITOR_CONTRACT_DIR` when running the JVM suite
so both Node and Worker generated responses are parsed by Android.

For repeat mobile-data checks, use only a disposable Hub with synthetic data
and a new random test secret. The local fixture server now accepts these optional
environment variables:

- `TOKEN_MONITOR_FIXTURE_SECRET`: a disposable secret; HTTPS mode requires at least 32 characters.
- `TOKEN_MONITOR_FIXTURE_TLS_CERT` and `TOKEN_MONITOR_FIXTURE_TLS_KEY`: certificate-chain and key files for an explicitly configured test HTTPS endpoint.
- `TOKEN_MONITOR_FIXTURE_PORT`: local listener port, default 17321.

Run `node tools/fixture-hub.mjs`. It binds only to loopback, including in HTTPS
mode. A separately approved disposable HTTPS reverse proxy can reach that listener;
this command does not configure a proxy, open a firewall or deploy a Worker. It
serves committed synthetic fixtures, rejects writes and never reads desktop data.
Do not reuse a production Hub secret. Remove the test endpoint and secret after
the phone check. Keep keys and raw test logs outside tracked files.

For live-update checks, use a proxy that passes SSE without buffering. Cloudflare
Quick Tunnels do not support SSE; use a disposable SSE-capable endpoint instead.
The fixture above sends an initial snapshot and heartbeat comments; use the pinned
Hub contract harness or a synthetic changing fixture to verify freshness and
changed-stats events. The candidate phone results are in [Validation](VALIDATION.md).

On the phone, use the preview package and mobile data with Wi-Fi and Tailscale
off. Confirm the new switch starts off, public HTTP is refused, HTTPS pairing and
live updates work, and the header and Hub status say Internet (HTTPS). Confirm
turning the switch off stops internet requests, then test a bad certificate and a
hostname mismatch against disposable endpoints. Recheck Tailscale and the existing
home fallback separately. Record the exact APK and outcome without publishing real
addresses, credentials or phone identifiers. A self-signed or user-CA certificate
must fail; do not weaken app trust for the test.

## Desktop v0.81.0 checks

I exercise the released Node Hub and Worker with v4 streams, including revisioned
freshness clocks, content patches, explicit nulls, removals and forced complete
recovery. Android reconstructs every captured revision and checks malformed
patches, revision gaps, older-Hub snapshots and the five-second publication limit.
The Volcengine collector runs with a fake CLI response; no provider login or
external request is used. Synthetic frame sizes describe the fixture workload,
not measured phone bandwidth or battery savings.

## Desktop v0.82.0 checks

I exercise both released archive implementations, then send their synthetic
results through the Node Hub and Worker. Android checks observed, partial,
legacy and rejected model evidence, missing saved input, lower/zero corrections
and unrelated sessions. Legacy Codex cache estimates stay in the wire cache but
are suppressed in Home and Sessions; Claude estimates and cache-hit usage remain.

## Desktop v0.83.0 checks

I inject synthetic OAuth, CLI and Trae web responses into the released collectors,
then read their results through Node and Worker. Tests cover Max/Ultra and Team,
weekly-only quotas, explicit zero, missing data, credit summaries and expired
sessions. No real account, CLI process or deployed Hub is used. The native tests
check plan labels and partial quotas on Home and Limits. Earlier archive and v4
stream contracts remain in the same gate.

## Desktop v0.84.0 checks

I run the released Manus and Muse collectors with injected sessions, CLI results
and web responses, then pass the synthetic records through the actual Node Hub
and Worker. Cases cover Manus daily/monthly allowances, spendable credits,
zero/negative balances, missing data and expired sessions. Muse cases retain
separate CLI devices, one web product, stale web readings, zero quotas and the
additional-token label beside its original USD balance. No provider network,
credentials or desktop sign-in is used.

Android retains the provider source and reset description. The same display
helpers identify Muse products on Home, Limits and widgets; row state follows
the web product across devices while CLI rows remain device-local. A rounded
website token label stays text and does not enter usage or rate calculations.
The corrected-throughput fixture checks positive and empty counters through
both Hubs. The collector correction itself remains on desktop.

## Desktop v0.84.1 checks

The released-collector contract pins the Kiro usage probe to v2 and checks its
unsupported-flag and legacy-summary fallbacks with synthetic child processes.
No real CLI is started. Zero, sign-out and unreadable reports pass through both
Node and Worker responses. Copilot cases cover unlimited Chat without a reset
and finite Premium with a reset; native Home/Limits checks retain this existing
Android presentation. Older Manus/Muse fixtures and all earlier cases remain.

## Desktop v0.85.0 checks

The released-source contract checks optional hardware hints through Node and
Worker: all supported kinds, retention on older updates, an explicit generic
reset and unknown/missing values. Claude Desktop title fallback, native-title
priority, rename/removal and off/on/revoked consent use only a synthetic home.
Android tests cover Sessions-only filtering, whole mixed-tool groups, combined
search, missing selections, hidden-title search and Devices/Home hardware icons.
Remote-session badges and icon overrides are desktop presentation, not Hub
fields to infer. No networking, lifecycle or widget geometry changes.

### Desktop v0.86.0 checks

The pinned-source contract also executes the desktop DeepSeek feed summarizer
with synthetic incidents, without contacting a status site. The collector checks
exercise Command Code billing periods with synthetic HTTP responses through Node
and Worker. Versioned fixtures retain reported balances and resets alongside
optional cycle durations. JVM and native tests exercise the bounded Android XML
reader, unknown statuses, malformed feeds and external-entity rejection.

### Desktop v0.87.0 checks

The pinned-source harness runs the OpenDesign collector with synthetic workspace
and quota responses. The resulting windows go through Node and Worker before
Android parses them. The upload check applies a desktop delta with an explicit
zero and a history correction, rejects a stale revision and checks the subsequent
reads. Status cases use the released catalog and summarizers for OpenCode, Zed
and Copilot, including malformed responses and unrelated GitHub incidents.

## Desktop model names and Live status

For [#146](https://github.com/The-Minion-oOo/token-monitor-android/issues/146),
I checked the released desktop v0.87.0 alias route and resolver from the commit in
`upstream.json`. The contract exports the renderer’s alias resolver with the Hub
and Worker into an isolated directory. Synthetic settings are seeded internally,
then authenticated GET responses and resolver expectations feed Android tests.

The local matrix covers 475 JVM tests, lint, a debug build, all 144 native tests
on each of API 36 and API 37, all 12 locale packs, documentation links, release
metadata and 14 Node tooling tests. The Node and Worker contract checks use
synthetic data. API 26 optimized startup is also a required CI check.

I reviewed the full diff and fixed rejected-alias-secret handling and repeated
alias preparation across widgets. Focused tests cover revision changes, restored
settings, older Hubs, GET-only behavior, redirect rejection, secret rejection,
saved widget names, short and extended reconnects, conversation priority and Stop.
The screenshot pass also caught raw names in history drill-downs. I applied
the shared display projection during off-thread history preparation.
The extended screenshot test initially selected a grouped-row control on a single
session. I corrected that selector and reran the gallery on both emulators.

Only emulators were available. Promotion, reconnects and a normal Live session on
my phone remain open in #146.

### Promotion check

On API 37, I inspected the actual posted notification before and after adding the
permission required by Android. The promotion pair below compares the baseline
APK with the permission-only build. Final content has its own captures.

| Reading | Baseline | With permission |
| --- | --- | --- |
| `canPostPromotedNotifications()` | false | true |
| `hasPromotableCharacteristics()` | true | true |
| Posted `FLAG_PROMOTED_ONGOING` | false | true |

### Synthetic comparisons

The app and widget pairs render the same synthetic snapshot with raw names first,
then the desktop settings. Reconnect captures render the old notice, the quiet
initial state and the held notice. The repository fixture separately tests the
three-second timing gate with real sockets. Notification content uses synthetic
100-token snapshots for sessions, critical quota and usage.

| Surface | Before | After |
| --- | --- | --- |
| Models | ![Before Models](images/issue146/names-models-before.png) | ![After Models](images/issue146/names-models-after.png) |
| Sessions | ![Before Sessions](images/issue146/names-sessions-before.png) | ![After Sessions](images/issue146/names-sessions-after.png) |
| Session details | ![Before Session details](images/issue146/names-members-before.png) | ![After Session details](images/issue146/names-members-after.png) |
| Home | ![Before Home](images/issue146/names-home-before.png) | ![After Home](images/issue146/names-home-after.png) |
| Device models | ![Before Device models](images/issue146/names-device-before.png) | ![After Device models](images/issue146/names-device-after.png) |
| Project models | ![Before Project models](images/issue146/names-project-before.png) | ![After Project models](images/issue146/names-project-after.png) |
| History models | ![Before History models](images/issue146/names-history-before.png) | ![After History models](images/issue146/names-history-after.png) |
| Pages Breakdown | ![Before Pages Breakdown](images/issue146/names-widget-before.png) | ![After Pages Breakdown](images/issue146/names-widget-after.png) |
| Promotion eligibility | ![Before Promotion eligibility](images/issue146/promotion-before.png) | ![After Promotion eligibility](images/issue146/promotion-after.png) |

| Reconnect state | Capture |
| --- | --- |
| Previous immediate notice | ![Previous notice](images/issue146/reconnect-before.png) |
| First three seconds | ![Quiet reconnect](images/issue146/reconnect-quiet.png) |
| Extended interruption | ![Held notice](images/issue146/reconnect-notice.png) |

| Notification priority | Capture |
| --- | --- |
| Running and waiting conversations | ![Sessions](images/issue146/live-sessions.png) |
| Quota at 15 percent or less | ![Quota](images/issue146/live-quota.png) |
| Usage | ![Usage](images/issue146/live-usage.png) |


### Desktop v0.88.0 checks

The contract executes the released Mistral and MiniMax collectors using synthetic
HTTP, credentials and isolated MiniMax auth files. It checks balances at zero
and below zero, missing allowances, Code points, plan windows, multiple API
accounts and failed-account retention through both Node and Worker.

Android parses those responses alongside the new client usage. The native
Limits check scrolls between MiniMax API and Code headings and verifies the
points amount. Existing model-name, reconnect and Live tests cover the merged
work included in this release.

### Desktop v0.89.0 checks

The new fixtures come from authenticated reads of the released Node and Worker
Hubs. They cover a last-used Codex model before token attribution, a newer
subagent, archived Claude usage and omitted or null model observations. The
Android tests check group totals, model aliases, search and the legacy label
fallback. Native tests cover the model label on Home and Sessions with session
titles visible or hidden. Gemini CLI reasoning is included in the Hub totals.

### Desktop v0.90.0 checks

I run the released Hark and Qoder collectors with synthetic responses, then
exercise both Hub implementations. The fixtures cover daily and monthly Hark
counters, USD top-up spend, separate Qoder reset times and an omitted zero-cap
allowance. The history cases cover overlapping dates, a day outside the
detailed history window and an incomplete contributor. Android tests check
the lifetime count, its fallback and the rendered Home and Limits readings.

### Desktop v0.91.0 checks

I seed the released Node Hub and Worker with subscriptions in all 14 currencies,
including a KRW top-up, and read them back through the authenticated subscription
endpoint. I also check the desktop ingest ceiling with synthetic requests and
exercise the Android currency chooser and payment display on emulators.

### Desktop v0.92.0 checks

I run the released Copilot and DeepSeek collectors with synthetic credentials
and responses, then read the Node Hub and Worker. The fixtures cover a healthy
and an expired Copilot login on the same device and the optional DeepSeek fees.
I also stall a Worker stream writer, check the bounded queue and replay the
recovery frames through Android’s receiver.

### Desktop v0.100.0 checks

The released Node and Worker Hubs preserve Antigravity context and the
reported Codex Work model, count synced Amp usage and leave Reasonix's
native views on desktop. The Android fixtures cover a missing or cleared
context reading, and the emulator renders both Home and Sessions from a
captured synthetic Hub response.

### Desktop v0.99.0 checks

The released Node and Worker contract checks read Antigravity activity and
T3 Code session identities after a synthetic compact upload. The fixture
checks that the Hub restores the activity calendar and keeps the same inline
session detail and omission flags. Android tests verify session grouping,
the activity indicator and its expiry.

### Desktop v0.98.0 checks

The harness publishes a synthetic fixed-range revision to the released
Node and Worker Hubs, then checks that ordinary authenticated stats still
include the untitled session and its project. Android parses that response
and uses the project label only when session titles are shown.

### Desktop v0.97.0 checks

The released-source harness checks built-in and standalone Node Hub health
and sends synthetic Notion credit pools through Node and Worker. The Android
suite verifies those responses and exercises both orders in Sessions.

### Desktop v0.95.1 checks

The released Node and Worker Hubs pass through Junie and OpenCodeReview usage
and context readings from recent sessions. Two synthetic devices verify Qoder
site and account separation, replacement of a matched cookie-only reading,
and two GLM Team projects with a duplicate reading for one project. Android
checks both response formats and renders the new tool names on the dashboard.

### Desktop v0.94.0 checks

The released-source contract checks that the Node and Worker Hubs require
authentication for account presentation, keep separate quota rows, publish the
settings revision, and return OpenCode product IDs. Android tests read the
saved fixtures and live contract outputs for shared names and per-provider
order. The dashboard tests also cover older Hubs and reconnects.

### Desktop v0.93.1 checks

The harness builds synthetic Git worktree metadata in an isolated source export,
then calls the released desktop project resolver and project rollup. Android's
fixtures verify that the Node and Worker responses contain one project with both
tools' usage and retain both sessions.

### Desktop v0.93.0 checks

I check both Qoder editions through the released Node Hub and Worker, verify
that the Qoder collector keeps its account key after a simulated cookie
rotation, and decode the resulting usage and quotas on Android. I also
simulate a replaced Worker and feed its new snapshot to Android’s stream reader.
