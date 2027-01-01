# Hub protocol compatibility

The v0.79.0 r2 release additionally retains optional `resetCredits` (including
expiry/grants), `usageSummary`, period `modelThroughput`, and subscription
`kind`, `intervalCount`, `binding`, `topUps`, renewal/end dates and notes. Missing
optional blocks keep older Hubs compatible. Top-up payments and recurring
amounts are separate, and all Hub requests remain read-only. The released-source
contract checks these normalized fields alongside the existing endpoints and
stream frames.

This Android app treats the desktop Hub as an external, read-only protocol.

## Verified baseline

The verified baseline is upstream Token Monitor **v0.109.0**, released 2026-12-13 UTC.
I check each release against the `Javis603/token-monitor` tag recorded in
`upstream.json`; that tag, not a local checkout, is the protocol reference.

Desktop v0.80.0 adds Muse Code session/weekly quotas and device-scoped observations,
Ollama API/Cookie credits and multiple Claude Web accounts alongside automatic
Claude Code readings. The parser keeps optional window `used` amounts for
reported spend and Ollama's legacy plan label. Included credit meters retain
their reported ratio; purchased balances and spend with `showMeter: false`
do not acquire an invented percentage. Zero and negative purchased balances
remain distinct from missing data. Credentials and account management stay on desktop.

The v0.79.0 fixtures include OmO Native (`senpi`) independently of Pi and Oh My
Pi. Reasoning is already included in its output count. OpenCode Console fixtures
come from the released collector through the Hub and retain Go quota windows
separately from the Zen USD balance. Missing windows stay absent, missing reset
times stay unknown, and a real zero or negative balance stays numeric. A failed
Go or Zen request does not discard the healthy source. Android reads the Hub;
it never receives the Console cookie or contacts the Console itself.

The current Node Hub binds to loopback when no secret is configured. A secret is
therefore required before the Hub can bind to a Tailscale or LAN address. The
Android app always sends the secret as `Authorization: Bearer <secret>` and
never prints it.

Reads with the secret also send `x-token-monitor-phone`: 32 lowercase hexadecimal
characters, random for each saved Hub and the same on both of its addresses. It is
a label for showing connected phones and never a permission. The released Hubs
ignore it. A Hub has to accept requests without it, because v0.117.0 and older
don't send it.

| Read endpoint | Authentication | Android use |
| --- | --- | --- |
| `GET /api/health` | No | Verify that the target identifies itself as a Hub. |
| `GET /api/stats` | Bearer secret | Main snapshot: periods, limits, devices, projects, sessions, and history preview. |
| `GET /api/devices` | Bearer secret | Retained per-device history. Android adds `?sessions=0`, which v0.115 and newer Hubs use to leave sessions out. |
| `GET /api/history` | Bearer secret | Daily/monthly totals and per-tool/per-model trend attribution. |
| `GET /api/subscriptions` | Bearer secret | Subscription dashboard. |
| `GET /api/sync/settings/modelAliases` | Bearer secret | Optional revisioned desktop display settings, fetched only by the visible dashboard. |
| `GET /api/stats/stream` | Bearer secret | SSE snapshots, complete updates, freshness and v4 deltas during active Live use. |

The Hub also accepts `X-Token-Monitor-Secret`; this app intentionally uses one
authentication style only. It does not call the Hub's ingest, subscription
write, or device deletion endpoints.

## Cloudflare Worker

I also exercise `worker/src/index.js` from the same pinned v0.109.0 commit locally.
Its snapshot read routes use the same Bearer authentication and unauthenticated Hub
identity check. Stream-v2 negotiates the same `snapshot`, complete `stats` and
compact `freshness` envelopes. Ingest changes may produce freshness-only events;
forced broadcasts such as subscription changes send complete stats. Heartbeats
are SSE comments. No Android protocol change is needed for those routes.

The Worker runs independently of the desktop process and reports a different
runtime/build identity. Its subscriptions response includes `ok`; Android ignores
that extra field. A Worker without a configured secret returns `503 secret_required`
for protected routes. The existing unavailable path handles it.

`check-hub-contract.mjs` exports the pinned Worker along with the Node Hub into
the disposable contract directory. Its sibling `check-worker-contract.mjs`
uses the actual Worker handler with in-memory synthetic storage and Request
objects; it does not deploy or contact any Hub. It verifies missing/wrong auth,
read responses, all three stream events, and conversation-content stripping.
Android compatibility tests parse those generated responses and retain sanitized
Worker fixtures alongside the Node fixtures.

## Errors and streaming

The verified Hub returns `{ "error": "unauthorized" }` with HTTP 401 for a
protected read without a valid secret, and `{ "error": "not_found" }` with
HTTP 404 for an unknown route. The app gives a specific safe message for those
conditions and does not surface request headers or the secret.

The v0.77.0 Node Hub can return HTTP 503 with `hub_stopping` while shutting down.
Android's existing unavailable/retry path handles that response and closed
connections; it does not change polling or stream processing frequency.

Android sends `x-token-monitor-stream: 2` when it opens `/api/stats/stream`.
The Hub sends an initial `snapshot`, complete `stats` events when values change,
and small `freshness` events for limit and device timestamps. Each data envelope
contains `stats`. The Hub also emits an SSE comment heartbeat. The app closes the underlying stream in
`onPause`, opens it only on a dashboard route, refreshes first on resume, and
retries a disconnected stream with 1–30 second bounded exponential backoff plus
jitter.

`HubStreamProtocol` treats complete and incremental delivery separately from the
stable snapshot parser. A freshness frame may update only the top-level update
time, stale threshold, limit freshness, and device freshness fields. It is merged
into the last complete wire snapshot by device ID, preserving periods, sessions,
limits, provider details, and retained device history. A foreground refresh still
replaces the snapshot with the current read endpoints.

## Fixtures

For v0.78.0, ZCode titles and parent links use the existing optional session
fields. Tool- and workflow-spawned children fold under their parent; deliberate
forks and side chats stay separate. Titles are absent unless desktop sharing is
enabled and disappear again when consent is revoked. Android's local title
preference can hide a shared title without changing desktop consent.

The v0.78.0 fixtures cover all five read endpoints, complete/freshness stream
frames and ZCode with sharing off, on and revoked. The contract harness creates
a synthetic ZCode database in its disposable home, runs the released metadata
resolver and passes the result through the actual Hub. Android never reads that
database or calls a title-policy write endpoint. Prompt and message sentinels
must stay out of every response.

For v0.77.0, `thirdparty` accounts with `adapterId: "newapi-account"` can carry
`balance.todaySpend`, `weekSpend`, `monthSpend` and `allTimeSpend` with a native
currency. Android shows only finite, nonnegative reported amounts, including
zero. Week is a rolling seven-day period. These provider billing totals do not
use MiMo's locally tracked labels. Other adapters retain their prior mapping.

Synthetic v0.77.0 responses from the pinned Hub cover all five read endpoints,
the live stream and provider billing in `app/src/test/resources/protocol/v0.77.0/`;
the retained v0.76.0 and v0.54.0, v0.55.0,
v0.56.0, v0.60.0, v0.61.0, v0.62.0, v0.63.0, v0.63.1, v0.64.0, v0.65.0, v0.66.0, v0.67.0, v0.68.0, v0.69.0, v0.70.0, v0.71.0, v0.72.0 and v0.73.0 fixtures prove backward compatibility. They contain no user secrets,
machine paths, account identifiers, or real usage. Parser tests cover every
read surface, the SSE envelope, omitted optional fields, and a future unknown
field. The compatibility parser maps only the fields the dashboard needs and
ignores the rest. v0.54.0 coverage includes project `tokens`, session counts
and times, device OS/cadence/history, limit labels and balances, and history
component provenance inside `perClient` and `perModel`.

v0.55.0 adds `capabilities.throughput` and the optional period fields
`timedTokens`, `timedOutputTokens`, and `timedDurationMs`. Android maps and tests
those values, treats absent or explicitly unavailable throughput as unknown,
and does not display a live period or per-model rate. v0.65.0 adds a separate
session-average generation speed when that session reports timed output.

v0.56.0 adds optional `windows[].boundaryKind` lifecycle wording and
`periods.*.sessions[].sessionKind` metadata. Android preserves both, renders
reset, expiry, and mixed boundaries accurately, and keeps older omitted fields
on their legacy behavior.

v0.60.0 adds optional session `contextTokens`, `contextWindow`, and tri-state
`turnEnded` fields. `false` means a recent turn is still running, `true` means
the turn ended, and an omitted value remains unknown; the parser does not collapse
those states. Android shows context use only when both positive values are present
on a recent Running or Finished session. The same fixture covers current Factory
percentage and credit allowance shapes plus stream-v2 complete and freshness events.

v0.61.0 keeps the read endpoint and session shapes stable. It normalizes Xiaomi
MiMo usage to the canonical `mimo` client, adds `devin` usage, and adds Cline and
Devin limit providers. Android recognizes those identities, keeps the legacy
`micode` label readable, and retains the existing Copilot and context-window
fields. Desktop-only Edge Dock, floating bubble, and macOS haptic changes do not
cross the Hub contract.

v0.62.0 keeps the five read endpoints and stream envelope. The Node Hub now
requires the secret in a header, which Android already sends as Bearer auth.
Usage identifies Oh My Pi as `omp` separately from `pi`. TypeSafe supplies a
credit-balance window and its plan in `accountLabel`; Devin may supply
`planLabel`. Android renders those available values and safely ignores optional
Claude reset-grant and provider usage-summary details it does not yet display.

v0.63.0 retains those endpoints, header authentication, and stream-v2 envelope.
The release changes mostly desktop presentation, collection, and limits-account
setup. Cursor may now send a locally resolved conversation `title` on a session;
Android reads that optional field and keeps its client/model fallback when absent.
The title is metadata visible in Home and Sessions, not a prompt or response body. The
new Antigravity and Qoder CN source checks affect desktop collection, not phone
access to the Hub. The v0.63.0 fixture is synthetic and follows the released
wire contract; it is not an unredacted Hub capture.

v0.63.1 leaves `docs/API.md`, the Hub routes, header authentication, and the
stream-v2 envelope unchanged. Desktop normalization now reports Cursor Auto as
`cursor-auto` across current usage and historical model buckets, while ZCode and
OpenCode usage includes disjoint reasoning tokens in the reported output totals.
Android preserves those server-reported IDs and counters without recomputing
them. The v0.63.1 fixture is synthetic and covers that data shape, not a real
Hub capture. Collection-worker and Electron renderer performance changes stay
on the desktop.

v0.64.0 keeps the five read routes, Bearer authentication, and stream-v2
contract unchanged. Muse Code uses client ID `muse`; its reported output already
includes disjoint reasoning tokens. Grok Build supplies optional title/project
metadata through the existing session shape. StepFun's optional plan name is in
`accountLabel`, used only for StepFun and TypeSafe when `plan`/`planLabel` are
absent. Coding Plan reports five-hour and weekly windows; Token Plan reports a
credit percentage whose reset may be absent. Codex's normalized plan labels and
OpenRouter's normalized resetting key allowance pass through unchanged.

Optional session `archived`, `deleted`, and `sourceDeleted` flags map to one
archived state so a recently closed session cannot show Running or context use.
Omitted flags remain false. Home derives its recent list from month/today and
does not invent sessions for rolling history ranges. The v0.64.0 fixture is
synthetic, covers every read endpoint and both stream event forms, and contains
no transcript or real account data.

When the desktop protocol changes, add a new versioned fixture directory and
tests before changing the Android mapping.

## v0.65.0 session metrics

The read routes, Bearer authentication and stream-v2 envelope are unchanged.
Sessions may provide nonnegative `inputTokens`, `outputTokens`,
`cacheReadTokens`, `cacheWriteTokens`, `timedOutputTokens` and
`timedDurationMs`. Android caps timed output at reported output and treats
missing/zero duration as unknown, not zero speed. The displayed tok/s is the
session average, not a live or per-model sampling rate. Cache hit is the share
of input served from cache: reads / (input + reads + writes). No cache traffic
means no reading; cache writes without reads can legitimately show 0%.

Optional `promptCache` contains `observedAt` and a `ttlSeconds` of 300, 1800,
or 3600. Missing, null or invalid estimates are ignored. As of v0.82.0, only Claude
rows show a rounded-up minute estimate until expiry; legacy Codex estimates are
ignored even in saved snapshots. Archived and future-dated
observations are suppressed. This is not a guarantee of provider-side retention.
The existing slow UI clock updates the label without another timer or request.

The optional period `modelThroughput` map is retained in the raw cached snapshot
and supports the opt-in recent per-model rate panel when readings are available. Desktop
provider usage-row visibility is a desktop setting, not a new Hub write API.

## v0.66.0 MiniMax Code and reported costs

The Hub routes, Bearer authentication and stream-v2 envelope are unchanged.
MiniMax Code usage uses client ID `mcode`, distinct from the `minimax` limit
provider and MiniMax model IDs. Android supplies its label and existing vendor
mark without renaming the wire keys. The new synthetic fixtures cover all read
endpoints, complete/freshness events, MiniMax's normalized five-hour and weekly
windows, title-free sessions and corrected current/historical costs. They are
contract examples checked against the released source, not real account captures.

Desktop custom pricing, including one-hour cache-write rates, changes the costs
the Hub reports. Android displays those values without recalculating prices or
adding another collector. MiniMax API-region selection, collection and device
management stay on desktop. `hubReceivedAt` belongs to the desktop's composed
local sync view, not a new Hub endpoint or phone upload timestamp.

The desktop's export privacy fix does not add titles to the Hub: existing Hub
ingress strips session text. Android retains its optional-title fallback and
local visibility setting for older or other compatible snapshots. Desktop JSON
export and large-transcript fixes remain outside the phone's read-only contract.

## v0.67.0 titles, MiMo products and shared settings

The existing read routes, Bearer authentication and stream-v2 envelope remain
unchanged. The additive `syncSettingsRevisions` marker is tolerated in complete
stats; a shared-settings notification still carries a complete snapshot.
Android does not fetch or edit the new shared alias/pricing documents. It
continues to display the Hub's reported model names and costs.

Session titles now require server permission and per-device desktop consent.
The isolated released-Hub check verifies default stripping, opt-in delivery,
revocation clearing stored titles, and prompt/message-body exclusion. Android
displays only received titles, subject to its local visibility preference;
an untitled replacement snapshot restores the client/model fallback. Android
does not negotiate consent or write title policies. Hiding titles locally is
not a cache-erasure control.

MiMo `accountLabel` distinguishes Console from Desktop Membership (and legacy
Membership). `accountKey` keeps products with the same display name separate.
Console wallet windows remain native-currency balances with no invented quota
percentage. Optional `balance` spend fields retain their reported currency;
today/week readings are explicitly labeled tracked, with `trackingSince`
when supplied. Month/all-time readings come from the provider. Missing,
negative or non-finite spend is not displayed. Membership's unlabeled weekly
window keeps the existing Weekly fallback.

CodeBuddy/WorkBuddy and Cherry Studio counters already include the desktop's
reasoning normalization. Android does not add those tokens again. Desktop
collectors, alias/pricing synchronization, title-sharing controls, export,
locale and window-management features remain desktop responsibilities.

## v0.68.0 observed usage and incomplete prices

The existing routes, Bearer authentication and stream-v2 envelope are unchanged.
Optional `unpricedTokens` identifies tokens without a known model price; `costUsd`
remains the known subtotal, not the price of all reported usage. Android retains
the count on periods, projects, sessions and daily/monthly history, including
`perClient` and `perModel` buckets. Period attribution uses `clientUnpricedTokens`,
`modelUnpricedTokens` and `clientModelUnpricedTokens`; a tool filter never borrows
global model attribution. Missing fields mean no reported unpriced count, and
zero cost by itself does not imply missing prices. Counts are bounded by their
reported token totals. History summary fields are tolerated; Android derives
its selected-range totals from the actual daily rows and live-day overlay.

Cost labels show the known subtotal plus the unpriced count. Widgets use `+ ?`
in their existing cost slots, or `— (?)` when all reported cost is unknown,
with an explicit unpriced count in the accessibility description. Cost heatmap
shading covers known subtotals; token shading still includes all reported usage.

A Codex session with both `usageSource: "codex-dots-local"` and
`usageCoverage: "observed-only"` is labeled **Dots · observed only**. It covers
local observations while the desktop was connected, not a complete history.
Android does not enable Dots, recollect usage or add reasoning tokens again.
Desktop normalization handles native-rollout precedence and deduplication.
Dots collection/visibility controls, MiMo cookie discovery, batch aliases and
Edge Dock changes remain desktop-only. Synthetic v0.68 fixtures and the isolated
released-Hub contract check cover the new fields and freshness retention.

## v0.69.0 session identity, relationships and activity

The routes, Bearer authentication and stream-v2 envelope are unchanged. Sessions
in `periods.today.sessions` and `periods.month.sessions` may carry the optional
fields below. An older Hub omits them and its rows display as before. None of
them carries conversation text, question content, call IDs or paths.

| Field | Meaning |
| --- | --- |
| `nativeSessionId` | Codex only: the conversation UUID from the first rollout record, shared by every continuation file of that conversation. The `client:sessionId` accounting key does not change. |
| `t3ThreadId` | T3 Code thread identity that joins continuations and delegated runs, including across providers. Equal values belong together. |
| `parentSessionId`, `parentClient` | The session that started a subagent or background review. `parentClient` names the parent's client and means the child's own client when blank; the Hub leaves it out in that case. Top-level sessions and forks I make myself have neither. |
| `liveActivity` | Claude Code and Codex only: `{ state, observedAt }` with `state` one of `running`, `waiting`, `idle` or `unknown`. |
| `waitingForInput` | Codex only: `true` while a native question call is unanswered. It is not an approval signal. |
| `models` | Per-model tokens, already on the wire. Android keeps only finite positive counts for grouped rows. |
| `grokBotSession` | Cursor: an explicit Grok Bot marker if a producer sends one. The v0.69.0 Hub does not forward it, so Android normally decides from the id and models. |

Android reads each field tolerantly. Strings are trimmed and blank when absent.
`liveActivity` is kept only for a known state with a non-blank `observedAt`.
`waitingForInput` and `grokBotSession` are true or false only when the JSON value
is a boolean, and unknown otherwise. The Hub itself discards a `nativeSessionId`
that is not a UUID or that conflicts across devices, and a `liveActivity` for any
client other than Claude Code and Codex.

Grouping is presentation only. Each member keeps its own usage and the period
totals are untouched; a group sums its members once and never adds the session a
link points to a second time.

- Codex rollout files that share a `nativeSessionId`, and children that name a
  `parentSessionId`, collect under the main session with combined usage.
  Background reviews group as **Codex Auto Review**.
- Sessions that share a `t3ThreadId` group first, then parent links are followed,
  so a T3 Code continuation or delegated run folds into its main session.
- A Cursor conversation whose ID starts with `sand-subagent-`, or that has
  positive tokens on a `grok-bot-*` model, is a Grok Bot record. All models in
  that conversation stay together, including Claude. The group counts activity
  records, not chat rooms or billable calls, and infers no parent conversation.

A session's activity state is decided in this order:

1. An archived session is idle.
2. A `liveActivity` observed within the last 30 seconds, and not in the future, wins
   for Claude Code and Codex unless its state is `unknown`.
3. Otherwise the transcript decides. `turnEnded: true` means finished while the
   session is recent. For Codex, `waitingForInput` within the last 10 minutes means
   waiting. Grok Bot usage is idle unless `turnEnded: false` explicitly reports
   an open turn. Any other session active within 10 minutes is running, and an older
   one is idle.

Waiting is shown as **Waiting for you** in Home and Sessions. The synthetic
v0.69.0 fixtures cover these shapes in the stats and devices responses and both
stream event forms. The released-Hub contract check ingests similar shapes into
the pinned Hub and confirms which fields survive and that question and activity
text stays out of the response.

## v0.70.0 CatPaw and MiniMax pay-as-you-go balances

The routes, Bearer authentication and stream-v2 envelope are unchanged, and
upstream's API document and Hub source are identical to v0.69.0. Two additions
reach the wire.

**CatPaw.** `catpaw` is a new tool ID with the label CatPaw. It is off by default
on desktop. Its models are not priced from the catalog, so usage normally
arrives with `costUsd: 0` and `unpricedTokens` equal to the tokens, in the same
period, session, history and attribution fields as any other tool; custom
pricing set on desktop can change that. CatPaw supplies no
project, title or context size, so those fields are blank. Android reads the ID
like any other tool and supplies the display name.

**MiniMax pay-as-you-go.** A MiniMax key set to API billing makes the `minimax`
limit provider report `accountLabel: "Pay-as-you-go"` and one window instead of
the Token Plan session and weekly windows:

| Field | Value |
| --- | --- |
| `kind`, `metric`, `label` | `billing`, `credits`, `Balance` |
| `remaining` | The spendable amount. Zero and negative amounts are real readings. |
| `currency` | `CNY` for the China region, `USD` for international. |
| `usedPercent`, `remainingPercent`, `resetsAt` | `null`. A balance has no percentage and no reset time. |
| `showMeter` | `true` on the wire, even though there is no percentage to draw. |

The Hub keeps one MiniMax account at a time, so a Token Plan key and a
pay-as-you-go key do not appear side by side. A response without a usable amount
gives no window and the status `unavailable`. Android keeps `remaining` as
sent, including its sign.

Other v0.70.0 changes do not alter the wire shape. Codex compressed session logs
now count on desktop, so Codex totals can be higher. Hermes reasoning tokens join
its history on desktop, and the desktop's build registry gains two build IDs.
StepFun sign-in renewal, the token number animation and the faster session lists
are desktop-side. The synthetic v0.70.0 fixtures and the isolated released-Hub
contract check cover the CatPaw client and the balance, including a zero and a
negative amount, and confirm that no key crosses the Hub.

## v0.71.0 Goose, Notion AI and WorkBuddy accounts

The read routes, authentication, stream envelope and session grouping are
unchanged. `goose` is a new client ID; Android keeps its reported usage, cost,
models and sessions without collecting or re-dating them on the phone.

`notion` is a Limits provider named **Notion AI**. Its included allowances use
the existing quota fields: **Rolling** is a `session` window of 360 minutes;
**Monthly** is a `billing` window. Both carry percentages, and a supplied
`resetsAt` is a reset, not an expiry. `planLabel` identifies Business or
Enterprise. The account key represents a verified user/workspace pair, so
different workspaces remain separate. Cookies, raw user/workspace IDs and
workspace names are not part of that reading.

WorkBuddy's known accounts remain separate even when one is stale or signed
out. Android shows their individual quotas and statuses. The optional combined
quota, browser sign-in and account management are desktop features; the Hub
does not send the combined display setting. I do not infer a combined quota
or add a sign-in path on Android.

The released-source check exercises Goose, normalized Notion allowances and
multiple WorkBuddy accounts. The Android fixtures also cover a monthly-only
allowance and a missing reset time. Pi/CodeBuddy transcript details, tray fixes
and Dots executor detection stay on desktop. Android still reads no transcripts.

## v0.72.0 Cursor unified plans and session metrics

The Hub's read routes and session wire fields are unchanged. Cursor unified
plans now export one **Included usage** window: `weekly` with an optional
weekly reset, or `billing` for an explicit monthly period. A missing weekly
reset must not borrow the billing reset. A positive **Prepaid balance** uses
`metric: credits`, `currency: USD`, `remaining`, and `showMeter: false`; it has
no percentage or reset. Zero, negative and missing prepaid amounts are omitted
by desktop. Legacy model, Grok Bot and on-demand windows remain separate from
the unified plan. Android continues to use the normalized windows as supplied.

Session rows sum the disjoint members' message, input, cache-read/cache-write,
timed-output and duration counters before calculating a grouped ratio. Each
member's timed output is capped by its output and excluded when its duration
is zero. Cache hit is read / (input + read + write); output speed is timed
output / timed seconds. Unreported cache counters stay unknown, not zero.
I don't infer the desktop renderer's cache-reported flag because the Hub does
not export it. A group keeps the main conversation title and latest member
time. The real-Hub harness and retained fixtures check these boundaries.

## v0.73.0 matched timing, Cursor quotas and title cards

Read routes and wire field names are unchanged. The collector now derives
`timedOutputTokens` from the same messages as `timedDurationMs`, including an
explicit zero for input-only timed messages. It folds timed reasoning into
output only for clients with disjoint output/reasoning buckets. Android uses
these supplied counters without reconstructing output from `tokenCoverage`;
older agents' approximate counters remain accepted as reported.
These are estimated output rates, not provider-side decoding measurements;
the source interval may include queueing, network or tool waiting.

Cursor's desktop probe now prefers current-period Included usage, including
zero, then the unified sand reading. A monthly summary is a fallback only for
an explicitly monthly plan. Android still reads normalized quota windows; it
does not make Cursor requests. The released-source harness stubs the HTTP layer
under the real probe, then sends its result through the Hub.

Complete snapshots replace corrected usage, including zero. Freshness updates
preserve that replacement and never restore earlier counters. Session archive
reconciliation remains on desktop. Claude Desktop usage is collected into
`claude`, and Windows Goose usage into `goose`, rather than new Android clients.

Oh My Pi may synchronize a title card beginning with a private-use font icon,
a space, and a one-to-six-character uppercase/digit code followed by a colon.
`sessionTitleForDisplay` hides that icon only for `omp`, retaining the code and
text. It never changes the stored title or bypasses title privacy. Transcript
bodies and tool records remain local to desktop.

## v0.74.0 through v0.76.0 projects, activity and quotas

The five read routes, Bearer authentication and stream-v2 envelope are unchanged.
Project rollups gain an optional `models` map keyed by normalized model ID. I
keep it in the wire adapter and domain model, and bound displayed shares to
the project total. Tokens outside the map remain **Unknown model**, including
all tokens in an older rollup that omits the field. Android never estimates a
model split from project cost or a period-wide model share.

Antigravity sessions can carry `parentSessionId`; the existing grouping logic
folds them under the visible parent and labels an orphan as a subagent. DeepSeek
Harness project attribution arrives through the existing project fields.
Grok reasoning joins output exactly once on desktop; Android reads those totals
without adding reasoning again. Repeated daily-history merges retain explicit
`unclassifiedTokens: 0` so classified input remains classified in rolling ranges.

Grok Bot identity survives model aliases and different period copies. Recent
cloud usage alone cannot prove that a bot is running. An explicit open turn
is required; a recent ended turn still reads Finished.

Antigravity's **Gemini 4 Argon** allowance is a separate normalized window.
Missing percentages remain null and can carry `showMeter: false`, while a real
zero remains exhausted. Limits labels an absent value **Not reported**, not
Available. The contract harness runs the released quota mapper and pool reducer
with synthetic probe results; it never reads an account or starts a collector.

Home list counts are local presentation preferences, not Hub settings. Desktop
notch/dock behavior, collection priority and quota-probe fixes remain on desktop.

## v0.82.0 archive evidence

The Hub retains optional session `modelTokenComponents` in complete and v4
stream bodies. Android preserves that wire data in its cache and reads the
Hub's already classified period/model breakdown maps. It does not reimplement
archive reconciliation or divide legacy multi-model session counts by ratios.
Missing or rejected evidence remains Unclassified; explicit lower and zero
corrections replace the reported total. The released-Hub checks cover both
session and client archives, partial coverage and unrelated live sessions.

## v0.83.0 Claude plans and Trae credits

Recognized Claude plan names in `accountLabel` supply the plan when explicit
`plan` or `planLabel` is absent. Other legacy account labels are not treated as
plans. Android displays the reported Max/Ultra names without renaming Team or
rewriting account identities. Weekly-only CLI readings contain just a weekly
window; absent session quota stays absent, and an explicit zero remains zero.

Trae CN's browser-session collector exports the existing credits window and
balance shape. Android reads the reported percentages, `used`, `remaining`,
currency and meter choice while retaining the full wire snapshot in its cache.
Zero total has no inferred percentage, overdrawn credits
remain exhausted, and the collector does not invent a reset date. Cookie exchange
and desktop proxy settings do not add phone credentials, requests or permissions.

## Desktop v0.86.0

The read endpoints and v4 stream shape are unchanged. Released-source fixtures
check Command Code billing windows with actual 28–31-day durations and missing,
invalid or reversed period starts. Android preserves the reported balance,
currency, reset and meter; it does not use the optional duration to invent quota
history. Desktop quota-history observations remain local and are not sent to
either Hub.

DeepSeek service status is separate from the Hub. Android reads the official
`https://status.deepseek.com/feed.atom` feed instead of the retired mirror.
Synthetic feed cases are compared with the exact released desktop summarizer.
Responses remain capped at 1 MiB, DeepSeek redirects are refused, and XML declarations
that could load external entities are rejected. Empty, truncated or invalid
feeds show Unknown; unknown incident statuses remain active.

## Desktop v0.87.0

OpenDesign sends workspace-scoped allowances as session and weekly quota windows.
Android displays the reported plan, remaining percentages and reset times. A
missing window or reset remains absent. The desktop keeps the sign-in cookie
and sends the normalized quota readings to the Hub.

The desktop can negotiate upload revisions and write a delta to
`/api/ingest/delta`. I tested the resulting Android reads on Node and Worker
with zero totals, a corrected past day and a rejected stale revision. Android
uses the existing GET endpoints and v4 stream.

The Status screen checks 12 public service entries. OpenCode uses its JSON
feed and Zed uses Instatus. Copilot health, incidents and maintenance are
scoped to the Copilot and Copilot AI Model Providers components on GitHub's
status page.

## Ollama usage attribution

A compatible Hub can send optional `periods.*.codexOllamaTokens` in Day, Month,
and All Time. With token ranking, Android shows the Ollama portion on Home and in Tools
and subtracts the same amount from Codex. It bounds the count by the period and
Codex totals. An optional `periods.*.codexOllamaModels` map supplies per-model
counts within that same subset. Android bounds the map by the subset total and
the Hub's Codex model counts. The Ollama Models view combines those counts with
directly reported Ollama models and explains partial coverage.
The Codex Models view keeps the combined data. A missing count leaves tokens
in their original row. Cost ranking keeps the original accounting rows.

Rolling ranges use dated History rows. Android replaces the live day's saved
row with current totals, retaining its tool-to-model and Ollama detail.
Yesterday uses the saved date when the Hub has no exact publication.

When a visible dashboard shows Yesterday, Week, Last 7 days or Last 30 days,
it can read the authenticated fixed-range index for devices with a revision in
stats. Android checks the revision, observation time and selected dates. An
index keyed by date must cover every date in the window. Android checks that
the device history reconstructs the aggregate before replacing a device's
contribution with its exact totals. Other devices keep their dated history.

A Hub withdraws a device's revision after each upload until the desktop
publishes the next one. Android keeps the last verified index through that gap.
Its completed days stay in place and the device's live Today replaces the day in
progress. When the device starts a new day, Android uses dated history until it
reads a new index. An index keyed by date is read again after five minutes, or
sooner if it no longer covers the device's current day.

Android reads the index only. It does not download session or project pages.

Older Hubs keep the daily-history view. Its tool and model totals are separate,
so a model breakdown can cover only part of a range. The desktop's native Week
starts on Monday. Android keeps its existing locale-based start and uses an
exact Week only if the dates match or the Hub publishes all the individual days.

## Model alias settings

Released desktop v0.87.0 supplies `syncSettingsRevisions.modelAliases` in stats and
an authenticated GET settings envelope with `ok`, `version`, `revision`,
`updatedAt` and `value`. Version 1’s value contains `modelAliases` and
`modelAliasGrouping`. An empty Hub returns revision 0 and `value: null`.
Android reads a positive advertised revision and applies only a matching response.
Missing or invalid markers, 404 responses and unknown settings versions fall back
to raw names. Unknown additive fields are ignored. A read that fails in transit,
or answers for another revision, is retried on a later stats update after at least
60 seconds; a rejected secret stops work as for any other authenticated read.

Manual names are matched using the released resolver’s case, whitespace, dot,
underscore and hyphen normalization. Direct aliases take precedence and resolve
one hop. `duplicates` infers a shared leaf only for equivalent IDs present together,
while `prefix` permits a single prefixed ID. Vendor-specific suffixes remain
separate without a manual alias. Display folding sums the Hub’s reported token,
cost and unpriced amounts, preserving original session IDs, totals and wire data.
Display sums use reported prices. Widgets use the saved matching settings.

`model-aliases*.json` and `model-alias-resolver.json` under `protocol/v0.87.0/`
come from the pinned Node Hub, Worker and desktop resolver. The isolated harness
seeds synthetic settings through each disposable Hub’s internal setter, then
checks authenticated GETs and the stats revision. These checks run locally with synthetic data.


## Desktop v0.88.0

The released catalog adds `mistral` (Mistral Vibe), `prime-agent` and `jcode`.
Android displays the Hub totals directly. The desktop includes Jcode reasoning
in its reported output and total.

Mistral sends separate Included API and Included Vibe Code allowances plus an
optional credit balance. Windows retain their currency, reported percentages and
reset times. Zero and negative balances survive independently of missing quotas.

MiniMax `oauth` rows identify Code points and plan windows, while `api` rows
identify API billing. Points use `CREDITS`; API money keeps its reported currency.
Account hashes preserve multiple API accounts and failed-account rows. Android
shows each product separately. The optional `relatedAccountKey` peer hint is
unused by Android's list layout.

MiniMax API `balance` spend fields map to the existing provider spend rows.
The authenticated reads retain those amounts while public reads omit account
identity. Plugin quota modules are desktop presentation data outside the
registered Hub provider catalog.

## Desktop v0.89.0

The Hub may report `latestModel` for a session. Android accepts a bounded model
string and uses it for the row label and search. A missing, null or invalid value
keeps the earlier label fallback. The Hub resolves conflicts across observations.
For grouped conversations, Android reads the latest main continuation's model
and still sums attributed tokens across the whole group. A model can be reported
before its first tokens are counted.

The desktop catalog names the existing `gemini` client Gemini CLI. Its collector
counts reasoning separately from generated output. Android displays the Hub's
reported totals directly. Usage-day boundaries are set by the desktop collector
and arrive as date keys in history. Plugin quota modules are rendered by the
desktop app.

## Desktop v0.90.0

The released Hubs return Hark's daily and monthly counters as windows with
`used`, `remaining` and `limit`. A top-up is a separate USD spend window with
`showMeter: false`. Qoder personal and team credits are separate windows with
their own reset times. A zero-cap allowance is omitted by the collector.

Home trusts a nonnegative integer `historyPreview.summary.activeDays` when
the current stats also report `activeDaysComplete: true`. Older and mixed
Hubs can supply the recent activity grid without a lifetime count. A cached
full-history response cannot restore a count that the current preview no
longer confirms. The Hub deduplicates dates across devices. Android uses the
summary for the lifetime figure and the existing detailed days for the grid.

## Desktop v0.91.0

The Hub preserves the 14 supported subscription currencies. Every payment amount
is still stored in hundredths of a unit. Android displays JPY and KRW as whole
units and keeps two decimals for the other currencies. Cursor’s wire label stays
`Included usage`. Home and Limits display `weekly` as Weekly and `billing` as
Monthly.

The desktop producer can upload up to 2 MiB to updated Hubs. I checked
acceptance of a synthetic upload above the old limit and rejection above the new
limit on both implementations. Android reads the resulting stats and subscriptions.

## Desktop v0.92.0

The released Hubs keep distinct Copilot account keys even if one login expires.
Android uses those keys for its Limits rows. Account management and per-account
quota refresh run on desktop.

The authenticated stats response can include `searchSpend` and `fetchSpend`
in the DeepSeek balance. They are current-month fees in the balance currency.
Android shows the reported amounts in Limits. The Hub omits these fields from
public stats.

The v4 Hub stream can queue small frames while a slow client receives a large
frame. When the backlog exceeds its budget, the Hub sends a complete `stats`
frame with the current revision. Android takes that revision as the baseline
for the next delta.

## Desktop v0.102.0

Claude's local-command and interrupt fixes reach Android through the existing
`turnEnded` field. The released Node and Worker checks read the true and false
states and verify that Mistral Vibe tokens and cache reads still arrive in the
ordinary usage period. Model search uses the displayed names.

## Desktop v0.101.0

The released Hubs preserve Today's per-model timing counters under upload
pressure. Hermes Agent uses the existing parent-session links and timing
fields. Android uses the period's tool totals for the Sessions subtotal.

Projects → Total reads the inline rollup and shows the aggregate
`projectsIncomplete` flag. The separate `allTimeProjectRevisions` index and
project pages support desktop recovery of omitted rows.

## Desktop v0.100.0

The released Node and Worker Hubs retain Antigravity's existing
`contextTokens` and `contextWindow` fields. Android only shows context for a
recent session with a positive count and window. The contract checks cover a
reported reading, a cleared reading, Amp usage and the Codex Work model on
both Hubs. Reasonix's native views do not cross the wire.

## Desktop v0.99.0

The Node and Worker Hubs now preserve Antigravity's optional live activity
alongside the three-state turn flag. A fresh reading takes priority over the
last token timestamp. Archived sessions stay idle. T3 Code identity uses the
existing session fields. Desktop-only temporary rows before the first tokens
stay local.

After a compact upload, Android can read the restored calendar and accepted
inline session rows. Android still gets usage ranges from daily history. The
separate paged session details are part of desktop sync.

## Desktop v0.98.0

Desktop can publish exact fixed-range summaries through its separate
fixed-range endpoints. Android’s existing stats reader tolerates the
optional advertised revision and derives its ranges from daily Hub history.
Untitled session rows use the reported project label when session titles
are shown.

## Desktop v0.97.0

Node Hub health can report `deployment: "app"` for built-in Host mode or
`deployment: "standalone"`. Android shows the generic Node Hub label when
this field is absent or unknown.

Notion AI Standard and Select are separate billing windows with their own
credit counts, allowance and reset. Android uses the existing limit windows
and still reads Rolling and Monthly rows from older Hubs.

## Desktop v0.95.1

Junie and OpenCodeReview use the existing client and session fields. Android
reads context counts and windows for recent Grok Build, WorkBuddy, and CatPaw
sessions through the existing session adapter.

The Hub aggregates Qoder quotas by account and site, and GLM Team quotas by
organization and project. Android uses the rows the Hub sends and uses Qoder’s
reported region to label CN quotas. Older Qoder rows can omit the region.

## Desktop v0.94.0

The Hub keeps keyed quota accounts separate and exposes their shared names and
order through `GET /api/sync/settings/limitAccountPresentation`. Android reads the
document when the Hub advertises a revision. Home and Limits use the shared
names, and Limits applies the order within each provider. When an older Hub has
no document, Android uses the account details in its snapshot.

OpenCode windows can carry a `productId` such as `go` or `zen`. Android uses it
to label the window. Alibaba Cloud plan labels use the reported region and plan.

## Desktop v0.93.1

Desktop resolves linked Git worktrees before it rolls up project usage. Both checkouts
report the same project label in their sessions and contribute to one Projects total.
Android reads the existing project and session fields. The saved and released-source
fixtures cover the same rollup through Node and Worker.

## Desktop v0.93.0

The Hub reports international Qoder as `qoder` and Qoder CN as `qodercn`.
Android keeps those usage keys separate. The Qoder quota collector uses a
site-specific account key that survives sign-in when it has a stable user ID.
Android reads the current account key and reported quota windows.

A replaced Worker closes its old stats stream when its heartbeat can no
longer reach Durable Object storage. Android’s existing reconnect path
starts with the replacement Worker’s complete snapshot.

## Desktop v0.102.1

I checked daily Goose totals from both Hubs using separate reported dates for
carried-forward usage and a resumed session's dated call. The desktop collector
assigns the dates. Android reads the Hub's daily totals and retains Goose
attribution for Trends. Existing desktop History archives keep their recorded
totals.

The Hub now scopes title cleanup to a desktop pairing. I checked that cleanup
from the old pairing preserves titles from the current pairing and that revoking
the current pairing clears its titles while keeping the session and usage.
Android sees these changes in the usual authenticated reads.

## Desktop v0.103.0

The desktop now defaults Antigravity quota collection to CLI only. Node and
Worker Hubs combine empty, anonymous signed-out rows from reporting devices.
They keep reported CLI quotas separate by reporting device, including a real
zero remaining, and may keep a last reported window when its status is
`unavailable`. Android reads the existing `limits.providers` fields.
Home and Limits label that retained CLI reading **Unavailable**.

## Desktop v0.104.0

The updated Hub and Worker apply the shared Antigravity CLI plan label to the
existing `planLabel` field. Home and Limits use that field, including a cleared
label, while account names and order still come from the presentation document.

I checked that Devin CLI and Desktop usage share the `devin` client, older
Antigravity route names roll into their Gemini 4 models, and Vibe reasoning is
included in reported output. The desktop keeps undated Vibe usage in its
unrestricted total until it has a date. Trends reads the dated History reports.

## Desktop v0.105.0

I verified the existing snapshot and stream reads against the released Node
and Worker Hubs. The Edge Dock's quota history uses desktop-local observations.
Android Limits continues to read the Hub's current quota windows.

The Status screen reads MiniMax International from its public Atom feed.
MiniMax China reads its Statuspage summary. The two regions keep separate
status rows and display preferences. These public reads run while the Status
screen is visible.

## Desktop v0.106.0

I verified the released Volcengine personal-plan collector through the Node and
Worker Hubs. Agent Plan and Coding Plan arrive as separate quota rows. A failed
plan stays unavailable and a reported zero remains zero.

Alibaba Team publishes the credit-cycle reset on the existing `resetsAt` field.
If the account summary has no reset, desktop checks that the seats for the
product report the same future reset. Android displays a countdown for a
reported reset and keeps the remaining quota visible when the field is empty.

## Desktop v0.107.0

I checked the released headless agent's daily session and project publication
through the Node and Worker Hubs. Both preserved the inline Today and
Month totals and rows that Android reads from `/api/stats`.

Antigravity can report the collected plan as `accountLabel`. Android uses it
as a fallback when the Hub has no explicit plan or shared plan label. Quota
windows keep the numbers reported by the Hub.

## Desktop v0.108.0

Codex sends top-up credits as a billing window with `metric: "credits"`,
`currency: "CREDITS"` and `showMeter: false`. Android shows the reported
amount, including zero, or Unlimited. Reset grants still use `resetCredits`.

Antigravity can report a disabled five-hour window with a reason instead of a
percentage. Home and Limits show it as exhausted when the reason confirms a
weekly block and the weekly quota in the same group reports 100% used.
I verified both cases with the released Node and Worker Hubs.

## Desktop v0.109.0

The authenticated `GET /api/subscriptions` response can carry version 2 records.
Android reads the current plan from the top-level fields and shows earlier
plans from `periods` in the payment details. It shows a custom service name
when present and uses the custom account name for an explicitly unbound
record. Credited top-ups show the paid amount and the credited amount in their
reported currencies. The same reader accepts older responses.

I verified version 2 subscription reads and incremental usage through the
released Node and Worker Hubs. Both Hubs preserved a stale offline quota
when the same provider was disabled on another device.

## Desktop v0.111.0

The optional HTTPS address in desktop Host settings advertises an existing
reverse proxy. Android reads the same authenticated Hub endpoints through its
existing opt-in HTTPS route.

An Antigravity five-hour window blocked by its exhausted weekly quota can
still report its own reset time. Android shows the window as exhausted and
keeps that reset. An empty, unconfigured Muse Code entry is hidden when the
same Hub reports a current or retained Muse Web reading. A populated or retained
Muse Code reading stays visible.

## Desktop v0.112.0

Android shows the Hub's `raven` and `augment` client rows as Raven and Augment
Code. I checked both totals against the released Node and Worker responses.
Both Hubs also kept the Antigravity plan from the same signed-in account when
the CLI provided the newer quota. Android reads the resulting quota and plan
through its existing fields.

## Desktop v0.113.0

I checked the released Node Hub's coalesced live updates and verified that the
existing v4 reader accepts its snapshots, deltas, and freshness events.
The released Node Hub and Worker also preserve the fresh Muse Web quota and
the `unauthorized` status when the desktop session expires. Limits shows
“Sign in again” for that status. Sign-in takes place on desktop.

## Desktop v0.114.0

A used-up WorkBuddy package now counts towards the total until it expires. I ran
the released collector and checked that both Hubs return the same remaining
percentage and credit balance. Android reads them through its existing fields.

A desktop upload over the size limit gives up its oldest Month sessions before
the 30-day token breakdown. I checked that both Hubs keep the breakdown and that
Android reads it.

A sleeping desktop's fixed-range index ends on its last day. Android reads that
index up to that day and counts nothing after it, so a rolling range keeps its
model details past midnight. If dated history has a later row, Android uses
history for that device.

## Desktop v0.115.0

`GET /api/devices?sessions=0` leaves out each period's sessions. Android uses
only the device history from this response and reads sessions from
`/api/stats`, so it sends the option every time. Older Hubs ignore it and return
the full list. I checked on both released Hubs that nothing else changes.

WorkBuddy subagents carry the existing `parentSessionId` field. I ran the
released collector on a synthetic transcript and checked that both Hubs keep the
link and that Android groups the subagent under its parent.

Each device in `/api/stats` lists its own sessions. Live Flow uses that to show
which device a session runs on. `devices[].clientHealth` gives Android the reason
a tracked tool shows no usage or old numbers.

`devices[].agentVersion` is the version of the app that collects on that computer.
Javis's desktop sends its release number, such as `0.118.0`. Token Monitor Rust
sends its own, such as `0.1.0-preview.7`, which Android shows as Rust Preview 7.
A computer that leaves it out has no version in Devices.

A device with a large project list sets `allTimeProjectsOmitted`, and the Hub
serves that list in pages. While Projects shows Total, Android reads
`/api/all-time-projects?deviceId=…` for the page count, then each page with the
revision from `allTimeProjectRevisions`. It merges the devices by project label
and reads a device again after five minutes. The notice about missing projects
stays when any device's list is incomplete.

The community leaderboard runs on its own service, not through the Hub. Android
reads its public ranking after you allow it. See [Security](SECURITY.md).

## Desktop v0.116.0

A session can carry `t3ParentThreadId`. When T3 Code delegates a task to another
device, that device knows only the thread the task came from, so it publishes
the thread ID beside its own `t3ThreadId`. Android looks for a visible session
with that thread and groups the task under it. If none is listed, the task keeps
a row of its own, marked as a subagent. An ordinary `parentSessionId` wins, and
a value without its own `t3ThreadId` is ignored.

The conversation belongs to the device of its main session. Live Flow draws the
device line from there and names the helping device beside the subagent. I sent
one such pair from two synthetic devices through both released Hubs, then
grouped the answers in Android. Older Hubs leave the field out.

## Desktop v0.117.0

`GET /api/system` returns the latest totals of each computer that shares them:

```json
{"devices":[{"deviceId":"desk","cpu":41.5,"ram":8589934592,"gpu":null,
  "rx":250000,"tx":12000,"read":4000000,"write":900000,
  "total":17179869184,"ageMs":1200}]}
```

`cpu` and `gpu` are percentages, `ram` and `total` are bytes, and the other four
are bytes per second. A value the computer can't measure is `null`. The Hub
keeps one reading per computer, in memory, and forgets it after 45 seconds.
Computers report every 10 seconds while somebody reads and every 30 otherwise,
so Android asks every 5 seconds, only while System status shows. The charts
start when the page opens, because the Hub has no history.

A Hub without a secret answers 403, and an older one answers 404. Android then
explains what is missing and asks again once a minute. It never sends readings.

The Hub now prepares its live updates once for all listeners. The events are the
same, so Android's stream needed no change.

## Desktop v0.118.0

A reading from `GET /api/system` can carry `storage`, the size of all drives and
the free part in bytes:

```json
{"storage":{"total":994662584320,"free":380184330240}}
```

Older desktops leave it out, and Android then shows no storage row. A size that
isn't positive, or a free part outside it, counts as missing.

Vercel is a limit provider with up to three windows. `5-hour` and `Token Pass`
are percentages with an amount in US dollars behind them. `Gateway Credits`, and
a Token Pass of unknown size, have `showMeter: false`, so Android shows the money
without a bar. The Gateway balance can be negative.

A session whose turn has ended stays marked as finished when its
`liveActivity.state` is `idle`. `running` and `waiting` still win.
Antigravity's saved logins and an OpenCode subagent's `parentSessionId` use
fields Android already reads.
