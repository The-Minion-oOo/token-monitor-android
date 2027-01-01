# Architecture

## Product boundary

Token Monitor for Android is a lightweight, read-only window into one or more
desktop Token Monitor Hubs. It presents totals, limits, tools, models, devices,
projects, sessions, subscriptions, service status, and history without becoming
another collector or a remote-control client.

The desktop remains the source of truth. Pairing uses a private Tailscale address
and Hub secret, with an explicitly enabled home Wi-Fi address as an optional
fallback. A separate, off-by-default internet setting permits an existing
Hub at a public DNS name over HTTPS. It does not deploy a relay or expose a
desktop. The same read-only repository and parser serve all routes.

## Responsibility split

Desktop Token Monitor discovers local tools, parses their files, estimates
cost, checks provider limits, and aggregates device history. The Android app
does none of that. It reads the Hub over the selected route and presents
the synchronized result. This keeps the phone light and avoids duplicating the
desktop's adapters for dozens of tools.

```text
Desktop collectors → Token Monitor Hub → Tailscale, home Wi-Fi or opt-in HTTPS → HubRepository → HubSnapshot → Compose views
```

## Layers

```text
ui/         App shell, screens, presentation rules, ViewModel, ActivityHeatmap
domain/     HubSnapshot, UsagePeriod, DeviceUsage, LimitAccount, HistoryPoint, ...
data/       HubRepository
  protocol/ HubDtos, HubProtocolParser          complete wire → domain
             HubStreamProtocol                  SSE event → complete wire
  network/  HubApiClient, HubAddressValidator, EndpointFailover, HubDiscovery, BackoffPolicy, ServiceStatusClient, LeaderboardClient
  storage/  SecureConnectionStore, SnapshotCache, DisplayPreferences
  update/   ReleaseUpdates (published GitHub release check and verified APK)
widget/     Responsive RemoteViews, cached-snapshot pages, explicit Live service and controls
```

Screens receive domain models and callbacks;
they never see JSON field names, headers, or storage. The stable parser owns the
complete wire shape; the stream reducer owns incremental delivery. A desktop
protocol change is absorbed in `protocol/`, its versioned fixtures, and focused
presentation helpers before any screen needs to change.

Explicit unpriced-token counts stay separate from known cost subtotals through
the parser, live-day history overlay and selected-range aggregation. Shared cost
formatting supplies the full warning in app rows and a compact marker in existing
widget slots. Optional Dots coverage maps to a session flag; it does not introduce
a phone collector, new permission or another connection owner.

A visible dashboard reads the authenticated account-presentation document when
stats advertise a new revision. Home uses the shared names, and Limits also
follows the shared order within each provider. A missing document leaves the
Hub's original account names and the app's quota ordering in place. The document
is held in memory for the current pairing. Widgets do not request it. Android
uses the aggregate account rows as reported and retains optional quota product
IDs and Alibaba console variants for display.

New API account billing periods map to the existing Limits spend rows. They keep
their native currency and are distinguished from MiMo's locally tracked daily
and weekly deltas. Missing or invalid values stay absent; reported zero is retained.

Limit accounts retain their provider source so Muse web quotas and Muse Code
device observations have separate labels and row state. The web key remains
stable when its reporting device changes. Reported additional-token descriptions
stay text; they never become measured usage or throughput. Manus allowances and
spendable credits use the existing quota and balance presentation. These fields
add no collector, request or connection owner.

Optional `deviceKind` hints pass through the device adapter with a generic
default for old or unknown values. Devices and Home use the reported hint,
without detecting hardware or storing desktop icon overrides. The Sessions
tool filter runs after grouping and before text search, keeping every matching
conversation whole. It does not change Home, aggregate totals or requests.
Grouped-name search receives the same local title-visibility choice as member
search and rendering.


## Local presentation in the r2 release

The parser retains subscription kind, payment ledgers, bindings, renewal/end
dates and notes, plus optional provider reset-credit/grant and usage-summary
blocks. Missing fields remain absent. Top-up records use their dated payments,
not the normalizer's recurring-subscription default fields.

`DisplayPreferences` owns tool hide/pin/order, quota visibility, currency and
optional live-rate settings. Keys are stable protocol/local identifiers; their
translated labels are never written back as identifiers. Filtering copies the
presentation lists and keeps raw Hub totals intact. The Pages widget consumes
the same saved display choices without changing `WidgetDeckGrid` geometry.

Usage estimates remain USD internally. `UsageCurrency` applies a valid saved
automatic or manual conversion at display time; a missing rate falls back to
USD. Provider balances and recorded payments keep their reported currency.
`ExchangeRateClient` reads the desktop's public rate sources with bounded
timeouts and response size, no redirects and no Hub information. Automatic
refresh belongs to the visible app; widgets only read saved rates.

`LiveThroughputTracker` compares matched cumulative token/output/duration
counters, re-baselines on source/capability changes and discards regressed or
idle samples. The optional panel starts Off, expires samples after eight
seconds and does not create a faster Hub request or processing loop.

`AppLanguage` uses Android 13's `LocaleManager` and a private language preference
with wrapped contexts on Android 8–12. Activity recreation keeps repository
ownership in the existing ViewModel lifecycle. Explicit resource IDs translate
app copy; Hub names, notes, titles and protocol keys stay as received. Widgets
redraw from the cache on a language change. Packs are bundled and use platform
font fallback; there is no runtime translation request.

`DiagnosticReport` constructs a fixed allowlist of version/state fields. It
does not serialize repository state, errors, URLs or cached payloads. The UI
requires preview followed by an explicit copy/share action.

## Connection lifecycle

`MainActivity` forwards resume and pause to `DashboardViewModel`, which tells
`HubRepository` whether that dashboard is visible, using a token unique to each
ViewModel. Pausing or clearing an older screen releases only its own token, so it
cannot stop a replacement screen's stream. After an Activity pauses, the
ViewModel holds its existing dashboard ownership for up to 750 ms so a
configuration change can resume the same connection. Settings does not count as a
dashboard. Opening it releases that screen's ownership; an explicit widget session
can keep the same shared repository active on its lighter polling mode.

Refresh reapplies the calling screen's resumed dashboard state before restarting
the shared connection once. A paused screen or Settings cannot acquire streaming
ownership through Refresh. The last dashboard release still stops networking or
returns it to the explicit widget session's polling mode.

When a dashboard becomes visible the repository:

1. Reads a full snapshot: `/api/health` (unauthenticated identity check), then
   `/api/stats`, `/api/devices?sessions=0`, `/api/history`, `/api/subscriptions` with the
   bearer secret. After identity succeeds, those four independent responses use
   at most two concurrent GETs. They all finish before one complete snapshot is
   decoded and published. Every GET retains its own route/ownership checks;
   cancellation or a rejected secret closes the batch's pending sockets. A 404
   on an optional endpoint is tolerated; a redirect is refused so the secret
   cannot be sent elsewhere.
2. Opens `/api/stats/stream` with `x-token-monitor-stream: 4`. Each connection
   owns a `StatsStreamReceiver` baseline and revision independent of REST reads,
   caches and display state. Complete snapshots replace it. Deltas apply RFC 6902
   add/remove/replace with RFC 6901 paths atomically; deltas and freshness frames
   must match the baseline revision and advance by exactly one. Invalid patches
   or revisions throw back to the reconnect loop. A new connection starts empty.
   Older Hubs may send unrevisioned complete snapshots. Freshness renews only
   existing session activity observations and device health clocks.
   Every revision is applied on IO before the five-second display coalescer.
   Immutable trees wait without serialization; only the newest retained tree
   is serialized and decoded for presentation/cache. Patch count, pointer depth
   and reconstructed size are bounded. Complete recovery frames supersede any
   waiting update. Closing or pausing discards pending work. This reduces bytes
   for changing usage without dropping intermediate revisions. Synthetic frame
   comparisons are not phone bandwidth or battery measurements.
   Received JSON is checked for a maximum container depth of 64 before parsing;
   patch insertion depth and deferred serialization enforce the same limit.
   Complete frames use their received text length for the size budget. Deltas
   and freshness retain incremental size accounting.
3. On a recoverable failure, keeps the current snapshot and waits three seconds
   before showing one reconnect notice. Failures that retrying alone cannot fix,
   such as TLS, route, permission, redirect and missing-endpoint errors, name their
   cause; brief HTTP 5xx/408/429 errors, timeouts and drops keep the generic notice.
   Retries retain that notice until fresh data arrives, and it changes only when a
   different lasting cause is reported. A rejected secret still stops retries and
   reports immediately.
   `BackoffPolicy` keeps its bounded exponential delay and jitter while the
   dashboard is visible.
   An initial snapshot does not reset the retry count. A later stats/delta event
   or a connection lasting at least 30 seconds establishes a healthy stream.

When neither dashboard nor widget session needs updates, foreground network work
stops immediately and the pending cache write is flushed. The separate optional
background job can later take one bounded snapshot, as described below. Returning to the app repeats
step 1 before streaming resumes. Cached data remains visible while that request
completes.

State changes are serialized on the main dispatcher; sockets, snapshot parsing,
and queued cache writes use IO dispatchers. Each shared repository run owns a closable
HTTP client and a generation token so cancelled work cannot replace newer state.
A callback active only while a dashboard or explicit widget session needs it restarts the connection when routes change.
The off-by-default Hub timing option labels Activity lifecycle, ownership,
network callbacks, connection-run boundaries, route kinds and retry waits using
fixed enums and numbers. These observations do not change restart eligibility,
backoff, request count or publication timing. Request timings share a diagnostic
run ID so a cancelled run can be distinguished from its replacement.
Reconnections fetch a full snapshot to recover missed history. Subscription
refreshes are single-flight and throttle retries of a failed version.

Startup reads and decodes the compressed snapshot on IO. Saved pairing state is
available immediately, and cached activity appears when loading completes. A
delayed cache read cannot replace a newer network snapshot or restore a pairing
that was changed or disconnected during loading.

Complete updates reconcile equal periods, sessions, projects, limits and history
on IO before publication. Unchanged data retains its existing references, so
Compose does not repeatedly compare independently decoded session collections.

Widget cache saves refresh the launcher only when no Live or Refresh collector
owns rendering. Explicit session stop and disconnect updates still redraw. A
coordinated refresh shares one snapshot read/decode across both widget types;
the pages widget prepares its data once for all instances in that refresh.

### Two addresses, one connection

`HubConnection` holds a primary address and an optional home Wi-Fi address.
`EndpointFailover` orders candidates with the address that answered last
first, tries the next when one is silent, and stops immediately on a rejected
secret because another address cannot fix that. Snapshot reads use the
ordered list. When a live stream drops, the address that was answering is tried
first again; only a failed connection moves the other address to the front.
The first dashboard snapshot uses a two-second TCP connection timeout for its
first plain-HTTP Tailscale health read when a permitted plain-HTTP Home fallback
remains and physical Wi-Fi/Ethernet is available. Other snapshot connections retain
the normal ten-second TCP timeout; response/body reads retain 35 seconds. This does
not race routes, send additional requests, skip identity or alter retry backoff.
Single-route, mobile-only, HTTPS, pairing and widget reads retain their budgets.
Later snapshots/reconnects in the same foreground run use the normal budget,
independently of whether the backoff attempt counter was reset by a healthy stream.
`HubRouteGuard` admits Tailscale routes only when a VPN's link addresses include
`100.64.0.0/10` or `fd7a:115c:a1e0::/48`. Home routes require physical Wi-Fi or
Ethernet, or that Tailscale VPN for an off-link private address. The encrypted
profile holds the confirmed network configuration digest for each home address.
Physical LAN requests require a matching configuration on the selected Android
network. The health check and protected reads use that same network, with a
fresh route check before each request. Missing network information fails closed.
Private names must resolve inside their range; failed/empty resolution and
public IPv6 answers are rejected. HTTP Hub reads and discovery probes bypass
the system proxy; HTTPS retains normal system proxy support.
The active address is surfaced to the UI so the header and Hub status can say
when the home route is in use.

The internet setting is persisted inside the encrypted pairing. Legacy records
without it decode as false. Public names gain HTTPS and port 443; Tailscale and
home routes retain their existing scheme and port defaults. Saving, the route
guard and the HTTP client independently revalidate targets before a request.
The internet setting cannot authorize a public address in the home fallback slot.
Android network security config trusts system CAs only. It permits cleartext for
private IP routes; code enforces HTTPS on internet routes. TLS failure messages
are shared by pairing and foreground delivery without exposing raw errors.

On API 37 and newer, `LocalNetworkAccess` excludes LAN routes unless Android's
local-network permission is granted. Tailscale remains eligible independently.
The UI requests permission only after a LAN action and resumes that action after
the Activity is resumed. Each HTTP request rechecks permission and run ownership.
Home-address repair verifies only the proposed address with the stored secret,
then saves that fallback while preserving the rest of the pairing.

### Pairing with a QR code

First-time setup and Add Hub share a local QR parser and address review for the
image picker and the in-app camera scanner. The camera action is available on
devices with a camera and requests permission when tapped. CameraX preview and
luminance analysis run only while the protected scanner is visible in the
foreground. No frame is saved. ZXing reads the QR and the scanner closes before
review. The image picker needs only access to the selected image.

Review shows the canonical address. A public HTTPS route requires the separate
internet switch, which starts off. Connect then reuses route validation, the
unauthenticated Hub identity check and encrypted profile storage. Rescanning a
known address verifies and selects or updates its saved Hub profile.

The code is one JSON object, and the fields are read by name:

| Field | Value |
| --- | --- |
| `type` | `token-monitor-hub` |
| `version` | `1` |
| `url` | The main address |
| `homeUrl` | Optional: a private home address, read only beside a Tailscale `url` |
| `secret` | The Hub secret, for both addresses |

Other fields are ignored, and so is a `homeUrl` that isn't a valid private
address, so `url` still pairs. A new optional field needs no new version. A change
to what these fields mean does. `planHubPairing` decides which saved Hub a code
belongs to. The main address is enough. The home address counts only with the same
secret, because private addresses repeat from one network to the next, and never
for a Hub with an internet address, which keeps its own entry. With two addresses,
`EndpointFailover` tries the main one first and then the home one.

### Finding a Hub on Wi-Fi

`HubDiscovery` enumerates the phone's private IPv4 addresses, derives up to two
`/24` prefixes, and probes each host's `/api/health` with a short timeout and
bounded parallelism. It touches only private ranges and never sends the secret.

A discovery result fills the form but does not change stored pairing. The
explicit test-and-save action is the boundary between discovery and persistence.

### A Hub that moved

`HubMoveController` runs the same search without a tap when
`HubRepositoryState.hubLost` says that no saved address answered, the dashboard
is visible, and `approvedHomeAddresses()` finds the phone on the network that was
approved for a saved home address. It searches once a minute for the first five
minutes, because a desktop may need a moment to open its Hub at the new address,
and every 10 minutes after that.

It looks on the port of the saved Hub first and on the default port only when
nothing answers there. A Hub on another port is marked with `HubMove.otherPort`,
and the notice says that it may be a different Hub.

`HubIdentityProof` then asks each Hub it found to show that it knows the secret:
`GET /api/health?challenge=…` returns `identity.proof`, an HMAC-SHA256 of a fixed
label, the challenge and the address the Hub was reached on. A Hub that doesn't
support this answers the usual health JSON, so it needs no version check.

A proven Hub is switched to at once; any other one is only offered in
`HubMovedNotice`. Both go through `useMovedHub()`, which checks the address with
the secret before it replaces the old one, and carries the network approval over
to it.

## Storage

| Store | Content | Mechanism |
| --- | --- | --- |
| `SecureConnectionStore` | Saved Hub names, addresses, secrets, phone labels and home-network approvals | AES-GCM with a non-exportable Android Keystore key and ciphertext in app-private preferences |
| `SnapshotCache` | Last successful wire snapshot for each saved Hub | Private gzip files written atomically, with the original cache retained for the migrated pairing |
| `DisplayPreferences` | Non-secret display choices | Plain app-private preferences, exposed as a `StateFlow` |
| `WidgetRefreshPreferences` | Background consent, interval, Wi-Fi choice and run metadata for each saved Hub | App-private preferences containing scheduling values only |

Backup and device-transfer rules exclude all four, so a phone migration does
not carry the pairing with it.

An existing single pairing reads as the first saved Hub and keeps its cache,
model aliases and widget refresh settings. A profile mutation commits the registry
as one encrypted record. A non-secret active profile ID selects local cache and
job preferences before opening credentials. Selecting a different Hub closes
the old clients, ends Widget Live, clears the displayed snapshot and gives the
existing dashboard owner the new connection. Queued writes keep the cache
that belonged to the Hub when the write was enqueued.

An unreadable registry pauses Hub work and opens Saved Hubs recovery. Retry
reloads the registry and reports a repeated read failure. Provider errors keep
the saved pairings available for retry. A missing or invalidated key or a
damaged record also offers a confirmed reset. Reset runs behind queued snapshot
writes and rechecks the record under the store lock. It commits a new key
generation and records pending cleanup before removing old readings and
retiring the previous alias. A later reset can finish interrupted cleanup.
The app keeps display settings and quota alert preferences.

Cache writes during foreground updates are coalesced to at most one per minute,
plus one when the app pauses. `SerialDiskQueue` preserves their order and keeps
repository shutdown behind the final save or clear operation.

Cache readers and writers share a process lock around `AtomicFile`. Cache reads
accept older SSE envelopes, and foreground writes store the normalized stats
object. The responsive widget updates after a saved snapshot, when resized, and
after each stats refresh during an explicit Live session; Android 12+ selects
compact, medium, or large RemoteViews using responsive size mappings. Older
Android versions receive portrait and landscape layouts. A separate fixed-layout
pages provider renders Overview, Limits, Breakdown, and Activity from one current
cache/session snapshot. It sends the launcher one complete 1.82:1 page bitmap
plus transparent native touch targets for Previous, Next, Open, Refresh, and
Live. It requests 4×2 but never switches composition when a launcher allocates a
different physical size. The selected page is stored locally per widget. This
avoids launcher collection transforms and keeps page changes local without fetching.
Neither provider registers a periodic widget update. On the background-refresh
branch, one separate persisted JobScheduler job supports explicit 30/60-minute
consent. It uses the shared repository for a bounded health/stats/history read,
never SSE, with main-thread admission and cancellation before foreground work.
Non-secret preferences retain consent, authentication rejection, failure age and
received response bytes. A failed run preserves the cache and marks it stale;
an older queued write cannot clear a later rejection. The job cancels when its
widget/pairing/consent requirements stop being true.
See [Android widget layouts](https://developer.android.com/develop/ui/views/appwidgets/layouts).

## Presentation

Quota alerts are off by default. When enabled, the repository compares fresh
quota readings from the dashboard, Widget Live or an opted-in periodic
refresh. An initial reading establishes the baseline. A low-quota alert
requires a crossing of 85 percent, and a reset requires a newer provider
measurement with lower usage and a new reset time. App-private preferences keep
each Hub's baseline across process restarts, using hashed window keys, dates
and percentages. Android notification permission and the app's notification
settings and quota notification channel all apply. Settings shows when Android
blocks delivery while keeping the saved alert choices. Hiding a provider on the
dashboard is a display preference. Alert text contains the alert type only.

`DashboardViewModel` owns the current destination, the return destination for
Settings, the connection form state, the display preferences, provider status
loading, and Wi-Fi discovery. It exposes everything as `StateFlow`s.

The Compose presentation layer renders the app from those flows. Its files are
split so that each file has one job. `TokenMonitorApp.kt` sets up theme and
motion and hosts the scaffold; `DashboardChrome.kt` and `Menus.kt` are the shell
around the content; `DashboardContent.kt` routes the selected view to one of the
screen files (`HomeScreen`, `BreakdownScreen`, `LimitsScreen`, `DevicesScreen`,
`ProjectsScreen`, `StatusScreen`, `TrendsScreen`), which share `DetailRows.kt`,
`Primitives.kt`, and `ActivityHeatmapGrid.kt`; `ConnectionSettings.kt` owns pairing
and settings. Shared presentation rules live alongside them in focused files:

- **Palette and typography.** `Theme.kt` holds `InterfaceTheme` (TM1's four
  desktop-customizable colors and TM2's additional chart color) and
  `Palette`, every color the app draws, resolved from a theme the way the
  desktop stylesheet does it: a light background flips the overlay, line,
  panel, and sunken surfaces, and semantic colors stay fixed. The palette is
  provided through `LocalPalette`; semantic color getters and typography live
  in `Theme.kt`. Typography is built once per text size setting. Widget RemoteViews
  resolve this same Palette; the theme preference changes both surfaces. A local
  widget redraw applies new colors without enabling Live or fetching data.
  A custom chart color changes K-line up candles, seven-day widget bars and
  active heat steps, not attributed bar-series or vendor colors. Default chart
  codes retain each preset's established bar color and heat ramp.
- **Layered themes.** `Depth.kt` holds what Calm dark and Calm light add: corner
  light, raised cards, tinted icon tiles and quiet colors. `Palette.depth` is null
  for every other theme, and each helper there then changes nothing, so a shared
  row or panel is written once for both looks.
- **Time.** `LocalNow` is a composition local updated every thirty seconds.
  Countdowns (`formatReset`) and relative ages (`formatRelativeAge`) read it,
  so labels stay accurate between Hub events without per-row timers.
- **Motion.** `LocalInteractionMotion` resolves the reduce-motion setting
  against the system animator scale. Every animation reads it and collapses
  to zero duration when motion is off. `DesktopEaseOut` is the desktop's
  easing curve. Token totals follow the desktop's token number animation:
  `DigitRoll.kt` ports its digit roll for the headline and breakdown rows, and
  Count up keeps the earlier rolling headline value. Bars and charts grow in on
  open, chevrons rotate, and views cross-fade with a small slide.
- **Menus.** `AnchoredMenu` is a popup positioned a few pixels off its anchor,
  replacing the stock menu whose screen-edge margin left a gap above the view
  switcher.
- **Periods.** `UsageAggregation.kt` maps Day, Month, and Total to Hub periods and
  computes Week, 7-day, and 30-day ranges from daily history plus today's live
  period. Rolling ranges have no sessions or projects because the Hub reports
  those only for its own periods.
- **Formatting.** `UsageFormatting.kt` centralizes cached formatters and stable
  labels; `VendorPresentation.kt` maps tool and model names to marks and colors;
  `SessionPresentation.kt` owns the Running, Finished, and Idle window plus
  context-window calculations. Those rules are unit-tested without Compose.
  Its OMP title-card cleanup is presentation-only: stored text stays intact,
  and the same title helper is used by Home and expanded/grouped session rows.
- **Home sessions.**
  `HomeSessions.kt` derives the five most recent sessions plus running overflow
  from month/today, deduplicated by client and ID. It uses the shared activity,
  context and slow clock helpers rather than new timers or requests. Archived,
  deleted and source-deleted wire flags map to one idle domain state. Existing
  stored Home module choices are retained when new defaults are added.
  Session speed/cache-hit readings and optional cache estimates share the same
  presentation helpers with Sessions. A local title toggle affects both views
  without changing cached wire data. No new background work is added.
  `SessionMetrics.kt` sums disjoint members' raw counters before calculating
  group cache-hit and output-speed ratios. Untimed output is excluded per
  member, not capped after aggregation. `SessionGrouping.kt` keeps the main
  title but uses the latest member time and combined message count. The Home
  and Sessions views share these readings; context and cache-TTL estimates
  remain individual-session information.
  Grouping and sorting run on a background dispatcher only when the month or
  today session lists change. The slow clock still updates row activity and
  running overflow without regrouping the lists.
  Home receives the two session lists directly. Preparation and prepared-row
  keys compare their references; changed lists are grouped on the background
  dispatcher and publish without a structural comparison on the main thread.

- **Projects and Home counts.** Optional project model maps pass through the
  wire adapter into `ProjectUsage`. `ProjectBreakdown` bounds each share and
  retains an explicit unknown remainder; expanded rows choose Tools or Models.
  `DisplayPreferences` stores independent 1–50 Home list counts locally, without
  changing saved module visibility/order, pairing, or widget composition.

- **Settings.** `ConnectionSettings.kt` sections collapse to a header with a summary,
  like the desktop settings list. A fresh install shows `WelcomeSetup` instead
  of Settings until a Hub is saved.

The Sessions list prepares conversation groups on a background dispatcher when
its session lists change. Search, tool filters, and sort reuse the groups.
Week, 7-day, and 30-day totals key off daily history inputs and the dashboard's
current day, so a transport timestamp or a session-only update does less work.

## Heatmap geometry

`ActivityHeatmap.kt` computes the rolling twelve-month contribution grid and
its intensity ramp outside Compose so partial or duplicated history is handled
deterministically and unit-tested. The Compose layer only draws the cells.
Home prepares this data when its Activity item enters the lazy list; other
dashboard screens do not prepare a hidden Home heatmap. Home and Trends merge
daily history on a background dispatcher, retaining the last result while new
usage is prepared. Their cache inputs include attribution and the source date,
but exclude session changes and transport timestamps within that date.

## Release notes and subscription spending

The build packs `docs/releases` into the app, so **What's new** needs no
connection. An update check that finds a newer version also reads the public
release list and shows the notes of every version in between.
`ReleaseNotes.parse` reads headings, bullets, bold text and links, and leaves
out the sections about installing. Keep release pages within that format.

`subscriptionSpend` follows the desktop's rules for plan changes, moved renewals
and yearly plans. Usage value appears only when history covers the same time as
the payments. Other currencies convert at the last fetched rate, or at the
desktop's built-in one until a rate is fetched.

## Live Flow and the leaderboard

`ui/live` draws devices, projects and sessions from the ordinary live stats.
The Hub's sessions don't name their device, so `sessionOwners` uses each
device's own list. A session that two devices report has no owner. A
conversation belongs to the device of its main session, and its subagents branch
below it with the device each one ran on. Running work is ordered by its start,
so new usage never moves a card. Finished work keeps the order it had, because
each `liveFlow` passes that order to the next. Speeds come from the same matched
counters as Live throughput. The moving lines are drawn without recomposing the
cards and stop with reduced motion.

`SpeedHistory` keeps the Hub's speed of the last five minutes for the chart. It
lives in `DashboardViewModel` and notes every new reading while the app is open,
on any view. Settings pauses the live updates, so nothing is noted there.
Nothing is saved either, so the chart starts empty after a restart or with
another Hub. A pause of more than 30 seconds leaves a gap in the line.

`ui/leaderboard` is separate from the Hub. `LeaderboardController` starts every
request and checks the permission first. The service publishes a new ranking
every minute, so a page from another version makes the app read the pages again
without the service's cache. The first page brings the picked person's place
along, and a refresh reads up to five pages again, two at a time, so the list
keeps its place. `RankReplay` turns the daily ranks into places within the
people shown. The lines and rows of a replay read the time while drawing, so a
frame composes nothing but the figures that changed.

## System status

`SystemController` asks the Hub while the page or its Home section shows, and
never otherwise. The ViewModel tells it which Hub that is, so another one starts
empty. `SystemHistory` keeps 15 minutes per computer in memory. Asking again
before a computer reported again returns the same reading a little older, which
counts once.

## Recap

`Recap.kt` in `domain` turns the merged history into one period's figures without
any Android code: which years and months are complete enough to show, days older
than the detailed window sharing their month's rollup, and which chapters have
something to say. `ui/recap` tells the story. `RecapPlayer` owns the chapter and
the clock, `RecapScenes` places the 36,000 sparks and the city's boxes, and
`RecapStage` draws them with OpenGL ES 3 in a `GLSurfaceView`. All words are
Compose, each on its own dark backing over the scene.

The scene draws at no more than 1080 pixels across. With reduced motion it draws
only when something changes and the chapters wait for a tap. A phone without a
suitable OpenGL ES 3 surface keeps the words and figures on a plain background.
Recap uses the snapshot from the moment it opened, so live updates don't restart
it. The shared picture is made on the phone and leaves it only through Android's
share sheet.

`RecapFilm` makes the video. The same `RecapStage` draws each scene on a thread
of its own, Compose draws the words for that moment into a second surface, and
both meet in the encoder's input surface. No picture is copied through memory.
Every frame waits for its words, so a slow phone takes longer and skips nothing.
`RecapPlayer` runs without questions there and passes quickly over the parts
that only build up. The file stays in the app's cache until it is shared or
saved. One older than a day is cleared at the next export or share.

## Deliberate limits

- The Hub does not synchronize prompt or response bodies, so the phone cannot
  render session transcripts.
- The app is read-only: no ingest, no account switching, no subscription
  edits, no device deletion.
- Desktop appearance, window, tray, collection, and credential settings remain
  desktop responsibilities.
- Widget Live is an explicit, bounded foreground service with a Stop notification.
  Background refresh is a separate opt-in periodic job; only that job is restored
  by Android after reboot. No app wake lock, boot receiver or analytics.

## Widget Live and motion

The dashboard and service acquire a main-thread reference-counted repository. A
visible dashboard uses the Hub's SSE stream for immediate updates. Widget Live uses
one authenticated `/api/stats` read every 30 seconds after its initial snapshot,
avoiding a full stream frame for every desktop ingest. Opening or closing the
dashboard switches delivery modes without running both. Turning Live off releases
the widget lease; changing pairing or disconnecting first cancels the session.

The service is START_NOT_STICKY, has a one-hour monotonic expiry, handles Android's
dataSync timeout callback, and does not request a wake lock or battery exemption.
Its absolute `elapsedRealtime` deadline includes deep sleep. Timed checks and a
screen-on callback stop expired sessions; every widget-owned request also checks
the deadline before opening a socket. Refresh does not extend an existing Live
deadline. An open dashboard can continue its independent foreground connection.
Refresh uses the same service for one snapshot with a 45-second timeout. First use
requests notification permission so Stop remains available outside the launcher.
Android sleep and connectivity can delay data; the widget always includes its last
successful update time and labels reconnecting sessions separately from Live.
The notification is reposted only when text visible to the user changes.

The midnight layout uses the existing upstream vector assets. Counts use full Long
precision with grouping. A native ViewFlipper slides the whole total only when
new data changes it; app Reduce Motion switches to a static TextView. This is not
the Compose per-digit renderer. No intermediate token values or animation timer
are sent through AppWidgetManager. Resizing adds quota rows and a seven-day chart;
missing history observations are shown as gaps.

The responsive widget's chart bitmap uses the chart ImageView's measured pixel
size. An unattached copy of the configured native layout accounts for individual
dimension rounding, weighted rows and font-dependent placeholder text without
changing launcher geometry. Each refresh shares dimensions for matching layout
sizes across widget instances, then discards the cache. Background refreshes use
a private measurement Looper that is stopped and joined when the batch ends,
including on failure; measurement never waits for the main thread while holding
the widget coordinator lock. No hierarchy is attached to a window.

## Desktop model names and Live status

The visible dashboard reads `GET /api/sync/settings/modelAliases` only after a
verified snapshot advertises a positive `syncSettingsRevisions.modelAliases`.
A matching saved revision avoids another request. An unseen revision gets one
optional read, and stream events with the same revision do not repeat it. A read
that fails in transit, or answers for another revision, may run again on a later
stats update after at least 60 seconds. Missing routes, missing revision markers
and unsupported settings settle the revision with raw model names.
The single repository owns that request with its existing generation, route,
identity, redirect and credential checks.

`ModelAliasSettings` follows the released desktop resolver. Manual aliases take
precedence, `off` disables inferred grouping, `duplicates` groups equivalent names
present together, and `prefix` also shortens a lone provider-prefixed name. Model
maps are folded into display copies using reported tokens and costs. Sessions
resolve labels while keeping source identities for grouping and search. View data derives
from the original wire cache, Hub totals and reported prices. Daily per-model
attribution is folded once during shared off-thread history preparation, so the
overview, charts, model explorer and day details share that projection.
Resolver preparation runs on Default
with reference-based Compose keys. Existing aliases remain visible while a new
snapshot’s discovered-model set is prepared.

The saved settings share the pairing’s private preference store and backup
exclusions. A new Hub or secret clears them. Widgets read the saved, matching
revision once per batch of launcher updates. Vendor marks retain a source model separately
from its display label. The renderer places folded rows using `WidgetDeckGrid`.

Widget Live computes conversation counts off the main thread from the existing
snapshot. It gives activity observations one 30-second polling interval of grace,
then falls back to the existing transcript rules. Quota priority uses the tightest
visible window at 15 percent or less. The notification keeps its one-hour deadline,
Stop action and notification equality check. Android requires the normal
`POST_PROMOTED_NOTIFICATIONS` manifest permission before eligible explicit Live
notifications can be promoted on Android 16.1+. Android applies the permission
and controls promotion through system policy.

On an unlocked Samsung phone with Android 17+, an eligible explicit Live session
uses the native card. Undocumented `ongoingActivityNoti` extras supply its icon, headline,
app name, expiry and the existing Stop action. The initial two-field automation
approach displayed a chip but Samsung labelled its expanded notification
"Gemini Intelligence". The card path avoids that heading. The standard BigText
views are rendered through public Builder methods before adding those extras,
so fallback notifications also retain the app's own identity and full details.
Samsung promotion is separate from Android's promoted flag for this card.

The card requires app notifications and promotion to be allowed and the channel
at least Low. Screen-off immediately withdraws the Samsung fields using prepared
text; the lock screen uses the ordinary notification. Samsung otherwise applies
assistant branding when its automation card is tapped there. Screen-on and unlock
events recheck eligibility without extending the deadline or requesting Hub data.
Earlier Samsung versions, other phone brands, Refresh and blocked promotion keep
the ordinary Android path. Existing snapshot and expiry checks compare eligibility
as well as visible text. The extras may change with phone software.
