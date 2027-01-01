# Desktop parity for v0.118.0

I compare Android with desktop tag `v0.118.0`, peeled commit
`4f931b9b37fb373cf59f2503b3fd024201ade713`. Android reads the usage collected by desktop.

**Android v0.118.0 r1** adds each computer's storage to System status and the
Vercel AI Gateway limits. Several Antigravity logins show as separate accounts,
OpenCode subagents sit under the session that started them, and a finished turn
keeps its mark while the tool stays open. Adding or switching an Antigravity
login stays on desktop.

**Android v0.117.0 r1** adds System status for the computers that share their
totals, a replay of the leaderboard's daily ranks, and a video of the recap.
The Hub carries only each computer's totals, so the top apps, temperatures and
hardware details of the desktop's System page stay on that computer. The phone
measures nothing about itself. The desktop's window and dock changes, its card
animations and the model names on its Live Flow cards don't apply to the phone.

**Android v0.116.0 r1** shows subagents in Live Flow with their tokens and
computer, groups work that T3 Code delegates to another device, keeps running
sessions in place, and uses the desktop's new icon. The phone names the
first five running subagents per session and counts the rest, unless only one is left. The desktop's Live Flow
animation, custom model prices and leaderboard uploads stay on desktop. Its
"Last 24 hours" view isn't released yet.

**Android v0.115.0 r1** adds a view of the community leaderboard, Live Flow, tool
health, usage export, the neutral Light and Dark themes, icons for every tool,
Turkish lira, local number units, release notes in the app, a subscription
summary, prepaid credit details, paged all-time projects, session devices and
model shares, and a Trends filter. Joining the leaderboard, quota history and
the desktop's 3D view stay on desktop. The Hub sends only current quota readings.

**Android v0.109.0 r1** shows version 2 subscription plan history, custom
service and account names, and credited top-ups. Use the desktop app to
edit plans and customize service artwork.

**Android v0.108.0 r1** shows the Codex top-up balance in Home and Limits.
The existing Tools and quotas settings can hide that row. A confirmed
Antigravity weekly block shows the matching five-hour allowance as exhausted.

**Android v0.107.0 r1** displays Antigravity's collected plan name when the
Hub has no explicit plan label. Headless agents can now publish daily session
and project breakdowns. Android reads their Today and Month totals and rows
from the Hub's existing summary.

**Android v0.106.0 r1** displays the restored Volcengine personal-plan quota
rows and the corrected Alibaba Team credit-cycle reset from desktop. The
Alibaba Team quota stays visible when the reset is unknown.

**Android v0.105.0 r1** uses the official MiniMax International feed in Status.
MiniMax China keeps its own status and display settings. Edge Dock quota history
uses observations stored on the desktop, while Android reads current quota windows
from the Hub.

**Android v0.104.0 r1** reads shared Antigravity CLI plan labels in Home and
Limits and follows the Hub's updated Devin, Gemini 4 and Mistral Vibe usage.
Edit the plan label under **Settings → AI Tool Limits → Antigravity** on desktop
after updating the Hub or Worker and the connected desktops.

**Android v0.103.0 r1** marks retained Antigravity CLI readings **Unavailable**
in Home and Limits. The updated Hub combines empty signed-out states and keeps
actual readings separate by device. Choose the source under **Settings → AI Tool
Limits → Antigravity → Connection** on desktop.

**Android v0.102.1 r1** shows Goose usage on the dates reported by the updated
desktop. Trends reads the existing History archive, which can retain past totals
calculated before this correction. I checked that both Hubs preserve the
currently shared session title through cleanup from an older pairing and that
revocation clears it.

**Android v0.102.0 r1** searches Models by the displayed name while keeping the
period totals and tool scope. I checked Claude turn status and the Mistral Vibe
usage fields on both released Hubs. Desktop manages account switching and
collects local usage.

**Android v0.101.0 r1** shows the selected tool's tokens, cost and period
share in Sessions. Projects → Total shows a notice when the Hub marks the
inline rollup incomplete. I checked Hermes Agent grouping and per-model live
timing on both released Hubs. Desktop can fetch separate all-time project pages.

**Android v0.100.1 r1** shows estimated spending for the selected tool and
the longest recorded activity streak. I verified both Hub implementations at
the new desktop tag. The desktop patch changes its dashboard layout,
animation, and workspace presentation.

**Android v0.100.0 r1** reads Antigravity context for recent sessions when
the Hub reports it. Amp collection runs on desktop. Android reads the
resulting usage and Codex Work model from the same Hub endpoints. The
standalone desktop dashboard, Live Flow and 3D view stay on desktop.

**Android v0.99.0 r1** uses live Antigravity activity from the Hub in Home
and Sessions. Related Antigravity and Kiro runs use the reported T3 Code
thread identity. Android continues to read inline sessions and the activity
calendar through the existing endpoints.

**Android v0.98.0 r1** adapts the desktop’s Settings cards with icons,
current-value summaries and larger tap targets. Untitled session rows can
use the project label. Android derives date ranges from daily history.

**Android v0.97.0 r1** offers **Newest** and **Most tokens** in Sessions.
Limits shows the reported Standard and Select Notion AI credit pools.
Settings identifies built-in and standalone Node Hubs when reported.

**Android v0.95.1 r1** shows Junie and OpenCodeReview as separate tools.
Limits labels Qoder CN, and Qoder accounts and GLM Team projects follow the
released Hub’s quota rows. Recent Grok Build, WorkBuddy, and CatPaw sessions
can show context remaining when desktop reports a count and window.

**Android v0.94.0 r1** shows shared account names on Home and Limits, and
follows the desktop order within each provider on Limits. Alibaba Cloud
identifies Bailian and Model Studio plans. OpenCode labels Go and Zen quotas
when the Hub reports the product. Manage accounts and credentials on desktop.

**Android v0.93.1 r1** shows the combined Projects total when desktop groups usage from a Git worktree with its parent repository. Project discovery and account setup run on desktop.

**Android v0.93.0 r1** shows Qoder and Qoder CN as separate tools. Each
edition keeps the usage and sessions the Hub assigns to it. Android reads one
paired Hub. Saved Hub profiles and switching are available on desktop.

**Android v0.92.0 r1** displays each reported Copilot account and its quota
or sign-in status. DeepSeek Search and Fetch fees appear in Limits when the
Hub reports them. I checked v4 recovery against the released Hub.

**Android v0.91.0 r1** offers all 14 desktop display currencies and shows
subscription and top-up amounts in their recorded currencies. Cursor’s
included allowance is labeled Weekly or Monthly in the dashboard.

**Android v0.90.0 r1** shows Hark allowances and top-up spend and recognizes
Inkling models as Thinking Machines. Qoder personal and team credits keep
their own reset times. Home shows lifetime active days when the Hub reports
complete history, alongside the recent activity grid.

**Android v0.89.0 r1** shows Gemini CLI usage and the last-used model reported for
Codex and Claude sessions. Groups use the latest main continuation while retaining
the full usage breakdown. The desktop sets usage-day boundaries and handles
quota history, plugin modules and local collection.

**Android v0.88.0 r1** names Mistral Vibe, Prime Agent and Jcode usage
and displays Mistral API/Vibe allowances and balances. MiniMax Code points and
plan windows appear separately from API balances and spend, preserving each
account's reported currency.

Desktop model aliases and grouping now carry into Models, Sessions and saved
Pages Breakdown rows. Reconnect notices wait three seconds and keep specific
connection errors. The Live notification prioritizes active conversations,
then a critical quota, then today's usage. I am tracking the remaining phone
checks in [#146](https://github.com/The-Minion-oOo/token-monitor-android/issues/146).

Android v0.88.0 r2 adds the native Live chip on eligible unlocked Samsung
phones running Android 17 or newer, with the ordinary notification while locked.

Desktop plugin quotas and OpenAI Platform credits use desktop plugin surfaces.
The current Hub provider catalog does not export those plugin modules.

I also checked restored Kiro readings and Copilot reset details against the
released collectors, Node Hub and Worker. Android continues to omit absent reset lines.

It retains Manus allowances/credits and separates Muse web quotas from Muse Code
device observations. Additional-token labels stay website text and retain the underlying dollar balance. Corrected
throughput counters come from desktop; floating dock and plugin resource changes stay there.
The initial Tailscale health
connection can yield to a permitted home fallback after two seconds when
physical Wi-Fi/Ethernet is present. The v0.81.0 r2 route, stream and
background-refresh protections are retained.
Claude plan labels now include Max/Ultra, and weekly-only quotas stay partial.
Trae CN credit readings use the existing credits shape. Desktop proxy settings
and browser-session credentials remain on desktop.

Items marked **r2** below were introduced in v0.79.0 r2 and are retained.

The v0.82.0 release removes Codex cache-expiry estimates while retaining cache
usage and Claude estimates. Corrected archived totals and observed model
breakdowns arrive from the desktop; missing evidence remains Unclassified.
Quota-alert plugins and plugin installation remain desktop-only.

Android retains the released v4 stream with ordered patches and recovery, reported
Codex/Claude reasoning effort, and personal Volcengine Agent/Coding Plan quotas.
Codex Pro labels follow the reported price tiers. Plugins and discovery remain
desktop-only. Phone bandwidth and battery savings are not measured.

The retained v0.80.0 support adds Muse Code session/weekly quotas, keeps its device observations
separate, and displays Ollama's included/purchased credits and monthly spend in
their native currency. Claude Web accounts appear alongside automatic Claude
Code readings. Login renewal, account enable/removal and Ollama credentials
remain desktop settings; Android reads the resulting Hub rows. Notch Panel
spacing, hover and session-summary changes remain desktop-only.

| Desktop feature | Android coverage |
| --- | --- |
| Totals and periods | Day, month, week, rolling 7/30 days and total; configurable default |
| Home | Reorder or hide modules; separate 1–50 item counts for Tools, Models, Sessions and Devices |
| Tools and models | Tokens, estimated cost, ranking, cache/input/output detail; tap a tool to filter models |
| Local item controls | **r2:** hide, pin and reorder tools; hide providers, individual quota windows, provider details and spend |
| Limits | Provider windows, remaining/used bars, reset/expiry countdowns, plan, source and optional account email; native-currency balances and spend |
| Provider details | **r2:** reset-credit counts, expiry and grant eligibility; reported TypeSafe period/today/week tokens, input/output, requests and estimated spend |
| Recorded payments | **r2:** recurring intervals and renewal/end dates, account binding, notes and dated top-up ledgers. Top-ups are not monthly subscriptions |
| Display currency | USD, AUD, BRL, CAD, CHF, CNY, EUR, GBP, HKD, INR, JPY, KRW, SGD, TRY and TWD with saved automatic or manual rates. Provider balances and payments retain their recorded currencies. |
| Live speed and burn | **r2:** optional recent aggregate/per-model output tokens/s or tokens/min from matched cumulative counters. Off by default; separate from existing session-average speed |
| Languages | **r2:** English, Simplified/Traditional Chinese, Korean, Japanese, Brazilian Portuguese, Spanish, Hindi, Gujarati, Bengali, Tamil and Telugu; follows the phone or an explicit app choice |
| Diagnostics | **r2:** preview, copy or share an allowlisted report with versions and state flags; no addresses, secrets, account identities, conversation text or cached responses |
| Devices | Token Monitor version, tool health, reported totals, clients, models, collection cadence, last upload and retained history |
| Projects and sessions | Search, expandable tool/model shares, reported titles and session relationships. Codex/T3 continuations and subagents are grouped; forks and side chats stay separate |
| Session context | Reported Running/Waiting/Idle state, context-window use, cache-hit percentage and optional prompt-cache estimates |
| History | Overview cards, daily heatmap, period comparisons, model/tool exploration, bars and K-line ranges; missing days stay missing |
| Service status | Public health, incidents and links for 12 service entries, including Copilot and both MiniMax regions. You choose which ones show |
| Live Flow | Devices, projects and sessions with recent speed, up to three of each, a speed chart of the last five minutes, and each session's subagents with their computer |
| Community leaderboard | Optional and view-only: rankings, profiles, search, Near you, daily rank trends and a follow list kept on the phone |
| System status | Optional: CPU, memory, GPU, storage, network and disk I/O of each sharing computer, with charts over 5 or 15 minutes from the moment the page opens |
| Recap | A year or month in 3D, with a picture or a silent MP4 video to share |
| Subscriptions | Monthly, yearly and total cost, 12-month chart, value of the tracked usage, plan history and top-ups |
| Release notes | Every version up to the installed one, and the versions an update brings |
| Export | Daily usage by tool or model as CSV, in the desktop's columns |
| Appearance | Desktop TM1/TM2 themes, independent chart colour, light/dark following, tool marks, compact totals, text size, reduced motion and number animations |
| Widgets | Responsive Usage widget and fixed four-page Pages widget; saved snapshots, one-shot Refresh, bounded one-hour Live and optional 30/60-minute background refresh |
| Connections | Recommended Tailscale, optional home Wi-Fi/failover and separate opt-in public DNS HTTPS with system-CA TLS |

Local visibility controls change presentation, never collection or the Hub's
accounting totals. Live-rate attribution depends on what the Hub sends; large
desktop sync payloads can omit per-model throughput. Android re-baselines when
sources or capabilities change and expires idle samples after eight seconds.
It does not infer a model rate from a lifetime average or request updates faster.

## Intentional desktop responsibilities

Provider sign-in, account management, collector settings, pricing/alias edits,
subscription editing, Hub hosting, device deletion and shared-setting writes
remain on desktop. Android does not read transcript bodies, local credential
files, collector logs or absolute project paths. Its diagnostic report describes
the companion, not the desktop's files.

Tray, notch, Edge Dock, floating bubbles, macOS haptics, global shortcuts,
Discord presence and desktop startup/window effects have no direct Android
equivalent. The phone uses native screens and launcher widgets.

## Evidence

Versioned fixtures and the pinned Node/Worker Hub contract cover the external
protocol. Emulator checks cover UI behaviour and local settings. Physical-phone
results apply only to the build named in [Validation](VALIDATION.md).
The broader feature follow-up is completed in
[#94](https://github.com/The-Minion-oOo/token-monitor-android/issues/94).
I closed the startup complaint in
[#115](https://github.com/The-Minion-oOo/token-monitor-android/issues/115)
after normal phone use no longer showed lag. The original transient stall's
underlying cause remains unconfirmed.

See [Architecture](ARCHITECTURE.md), [Protocol](PROTOCOL.md),
[Languages](LANGUAGES.md) and [Upstream sync](UPSTREAM_SYNC.md).
