# Changelog

## Unreleased

- Devices shows which version of Token Monitor each computer runs. Token Monitor Rust appears as "Rust Preview 7", because it numbers its versions differently.
- Home can list 1 to 12 limit accounts instead of always three, and its activity map can use tokens instead of cost. Both are under Settings > Main dashboard.
- On the Status page you can choose which services it shows. The page says how many are hidden.
- Live Flow has a chart of the speed over the last five minutes. It covers the time the app was open and leaves out the time in Settings, where live updates pause.
- On Android 8 and 9, a dark theme no longer has a white bar behind the white navigation buttons.
- Copilot has its icon on the Status page instead of a dot.
- In landscape, nothing hides under the navigation buttons or the camera anymore.
- On Android 8 to 11, the small widget has round corners instead of square ones behind its border.
- Sessions, Projects and Live Flow say when your Hub counts usage but doesn't send the list. Before, they said there was nothing yet today.

## v0.118.0 r1 — 2027-01-01

- I updated the desktop compatibility baseline to v0.118.0 and checked storage, Vercel limits, several Antigravity logins and OpenCode subagents against both released Hubs.
- A phone can pair by scanning a pairing QR code with the camera, or from a saved picture of it. The camera runs only while the scanner is open.
- One pairing code can carry the Tailscale and the home Wi-Fi address together. A phone that already has one of them gains the other and keeps its entry. Codes with one address work as before.
- When the computer with the Hub gets a new home address, the app looks for it on the home network. A Hub that proves it knows the shared secret is used right away. For any other Hub the app asks first, and your secret goes only to the one you choose. If a Hub answers only on a different port, the app says that it may be another Hub. It looks once a minute for the first five minutes.
- The app sends your Hub a random label together with the secret, so a desktop can show one phone as one phone on Wi-Fi and Tailscale. It says nothing about the phone and is different for every saved Hub.
- System status shows how much storage each computer uses and has available, and can sort by it. The desktop on that computer needs v0.118.0.
- Limits shows Vercel AI Gateway: the Token Pass with the money behind it, its 5-hour limit and the Gateway credits.
- When a tool has several accounts and emails are hidden, each one is named by its masked email.
- A session stays marked as finished while its tool is still open, instead of losing the mark.
- A provider that works with an API key says "Update API key" or "Add API key" instead of asking to sign in.
- With local number units, Home's tools and models keep their decimals, so 6000万 reads 6000.0万.

## v0.117.0 r1 — 2026-12-30

- I updated the desktop compatibility baseline to v0.117.0 and checked shared computer readings and the reworked live stream against both released Hubs.
- I added System status, a page and a Home section with each sharing computer's CPU, memory, GPU, network and disk. It is off at first and asks the Hub only while it shows.
- The leaderboard has Rank trends, a replay of the daily ranks behind the monthly and all-time lists.
- Recap can be made into a silent video in portrait, square or wide, with costs and names optional. The phone makes it and sends it nowhere.
- In Live Flow, finished sessions keep their order when late usage arrives, and a computer that only helped takes a free place before an unrelated one.
- A leaderboard refresh asks for two pages at a time.
- On the Pages widget, the status moves up when the date and time are below it, and the refresh icon stays beside the Live switch. Turning Live on or off no longer shifts them.
- The Activity and Breakdown pages of that widget write billions as 7.6B instead of 7616M, like the Overview, and the week's cost is no longer cut off.
- Android's list of widgets shows pictures of the real widgets. The old samples had a cut-off date and out-of-date content, and on Android 11 and older both widgets showed the same picture.
- The small Usage widget no longer cuts words off, with or without figures. The time of the last update always shows, and the refresh icon lines up with the text above it. A gray dot replaces the "…" beside the switch while it connects, updates or is out of date.
- The "%" in the widget's limits keeps its right edge on phones that draw it slightly wider.
- The Usage widget shows the whole "No quota windows reported" line when a connection has no limits. The small sizes, and larger ones in some languages, cut it off. The figure above it no longer moves down.
- The total on the small widget stays large at every height. The tools and the limits appear only when there is room for them.

## v0.116.0 r1 — 2026-12-29

- I updated the desktop compatibility baseline to v0.116.0 and checked delegated T3 Code sessions against both released Hubs.
- Live Flow shows a session's subagents with their tokens and computer, and running sessions keep their place while usage changes. Work that T3 Code hands to another computer sits under its session.
- The app and widgets use the desktop's new icon.
- The leaderboard asks for your own place together with the list, keeps its place in the first 250 after a refresh, and no longer shows when someone joined.
- In the Calm themes, the line under Home's total now follows the selected period and says what it covers. It showed the last 30 days whichever period was open.
- The Calm themes line up the details under each session, tool, model, project and device, and long session names are no longer cut short. Leaderboard rows and the quota summary are cards too.
- A confirmation closes the on-screen keyboard itself and keeps the focus on Cancel.
- A leaderboard profile has its own Day, Week, Month and All buttons, and going back keeps the list as it was. The profile page has cards in the Calm themes.
- The widgets show today's messages again instead of repeating the seven-day total, and no longer call the added-up active time "Active today", because it can pass 24 hours. On the Pages widget, the refresh icon and the page dots no longer touch the text.
- Messages in Trends keeps the counts of recent days after a quick update.

## v0.115.0 r2 — 2026-12-27

- I added Calm dark and Calm light, two themes with raised cards, soft light behind the page and quiet colors. Each tool keeps one color in its icon, bars and charts. They switch with each other when "Follow phone light and dark" is on.
- They replace Colorful. A phone that used it now shows Calm dark.

## v0.115.0 r1 — 2026-12-27

- I updated the desktop compatibility baseline to v0.115.0. The app asks the Hub for devices without their sessions, which it already gets from the main stats, so connecting downloads less.
- Recap headings in Hindi and Bengali no longer wrap early or split a word, and Portuguese has a single full stop on the streak page.
- Spanish times such as "hace 5 min" start in lowercase, and very large totals use T for trillions.
- I added Live Flow, which shows the device, project and session at work right now, with live speed.
- I added a view of the desktop's community leaderboard, with profiles, search and a follow list. It contacts the service only after you allow it, and it sends none of your usage.
- Home can list every account and limit with bars. Devices explains why a tool shows no usage or old numbers. Trends exports your daily usage as a CSV file.
- Limits has a subscription summary with monthly, yearly and total cost, a 12-month chart and the value of your usage. It also shows Claude's prepaid credit with its expiry and MiMo's gift and cash balances.
- App updates shows full release notes, including skipped versions, and what changed in the installed one.
- Sessions name their computer and split tokens by model. Projects under Total reads the full list from the Hub. Trends can chart only the tools or models you choose.
- Every popup is now a sheet from the bottom of the screen, with a close button, a swipe down and full-width buttons. Swiping on from the last page goes round to Home.
- Settings has a Help and feedback section that opens the GitHub forms for bugs and ideas. The diagnostic report moved there.
- I added Colorful, a theme with livelier icons and charts on the Default look. The Recap card says where to find it later.
- Chinese, Japanese and Korean can shorten large numbers with their own units.
- Every desktop tool and quota provider has its own icon, including GitHub Copilot, Kiro, Amp and Antigravity. ERNIE models have one too, and newer Hunyuan, Kimi and Muse names are recognized.
- I fixed five icons that Android's widgets couldn't load. The Pages widget stopped updating on a page that showed Gemini CLI, Goose, LongCat or Manus.
- I added the desktop's neutral Light and Dark themes. With "Follow phone light and dark" on, they switch with each other.
- An account name that is an email address is shortened while account emails are hidden.
- Costs can be shown in Turkish lira, and Tools calls Claude by the desktop's name. The theme and currency choices highlight only the one you picked.

## v0.114.0 r2 — 2026-12-25

- I added Recap, a 3D story of a year or a month with a drive through a city built from your days. Open it from Trends, or from Home when a new one is ready.

## v0.114.0 r1 — 2026-12-24

- I updated the desktop compatibility baseline to v0.114.0 and checked WorkBuddy credits and large uploads against both released Hubs.
- Yesterday and the rolling ranges keep their model details after midnight while a desktop sleeps.
- LongCat models and Gemini CLI have their own icons.

## v0.113.0 r1 — 2026-12-23

- I verified live usage and Muse Web quota reads against desktop v0.113.0.
- Period, range and chart buttons keep their whole words at large text sizes.
- The app and both widgets round shares the same way and show "<1%" for small ones. The Pages widget's Overview calls its seven-day total "7 days" instead of "This week".
- A day with unpriced tokens shows its cost as incomplete ("+ ?") on Home and in the heatmap. List text no longer shows through the bottom menu.

## v0.112.0 r1 — 2026-12-23

- I updated the desktop compatibility baseline to v0.112.0 and added the Raven and Augment Code tool labels.
- Tool and model details stay in place in Yesterday and rolling ranges while the desktop uploads new usage.
- I fixed the Usage widget's active time and streak, which were cut off in Korean, Chinese and Japanese. Both widgets now show when their numbers were read, and say OFFLINE or OPEN APP when they need attention.
- When a home network needs approval, Home and Settings ask for it with a Confirm button instead of reporting a broken connection.
- Ollama has its own icon and colour. Low quota windows stand out at the top of Limits, and large costs fit in the header.
- Sessions and Projects offer Today and Month when a range has no rows. Recent translations match each language's reviewed wording, and docs/GLOSSARY.md lists the terms.
- I refreshed the README illustrations and switched them to WebP.
- I updated AndroidX Core to 1.20.0.

## v0.111.0 r1 — 2026-12-21

- I updated the desktop compatibility baseline to v0.111.0 and documented pairing through an existing HTTPS reverse proxy.
- Home keeps the token counts aligned across Tools and Models as percentages change.
- Blocked Antigravity five-hour quotas keep their reset time. A working Muse Web reading hides the empty Muse Code placeholder.

## v0.110.0 r4 — 2026-12-20

- Tap Ollama in Tools to see the models the Hub attributes to it. The Models view explains partial coverage.
- I added support for exact Hub breakdowns in Yesterday and rolling ranges. Older Hubs continue to use dated history.

## v0.110.0 r3 — 2026-12-19

- I fixed the Ollama token split so it appears on both Home and Tools. The Codex row shows the reported cost and labels that it includes Ollama.
- I verified that stock desktop v0.110.0 keeps the original tool totals, model details and costs.

## v0.110.0 r2 — 2026-12-19

- I added an Ollama row to the Home Tools token ranking when the Hub reports its share of Codex usage. Day, Month and Total count those tokens once.
- Stock desktop v0.110.0 and older Hubs continue to show this usage under Codex.

## v0.110.0 r1 — 2026-12-19

- Verify Android against the released desktop v0.110.0 Node Hub and Cloudflare Worker.
- Label Gemini app limits separately from Gemini CLI usage. Check two Gemini accounts and Hermes Agent allowances and credits against both Hubs.
- Verify that Today and Month roll over at the device's local boundary when it stops tracking a tool, and that All Time keeps its earlier usage.

## v0.109.0 r4 — 2026-12-17

- Add Yesterday to the dashboard and the default range choices.
- Give saved-Hub reads a retry and offer a confirmed recovery when the local key or registry is damaged. Keep widget refresh preferences when only a verified Hub secret changes.
- Remember home-network approval per Hub and address so scheduled Wi-Fi widgets can refresh after reboot and first unlock.
- Show the last confirmed Live reading time, clear expired widget frames when the Live service process dies, and keep the stream through brief dashboard recreation.
- Format widget timestamps in the app's language and the phone's clock format. Explain when Android blocks quota alerts.
- Update the Gradle wrapper to 9.9.4 and the Gradle setup action to 6.5.0.

## v0.109.0 r3 — 2026-12-15

- Swipe between dashboard views and see the compact total after scrolling. Dates and the 360 dp layouts are easier to read.
- Translate the app's own text across all 11 language packs and keep usage figures in Western digits.
- Show reset dates and times on widgets and return to the saved reading after a normal Live expiry.
- Preserve the saved Hub registry during failed credential reads, handle duplicate device IDs, and bound finite Hub requests.
- Prepare Sessions grouping off the UI thread and reuse rolling totals between data changes.

## v0.109.0 r2 — 2026-12-13

- In Porcelain, make the active tab and filter easier to spot. Quota meters use provider colours, with orange and red warnings as a window runs low.
- Give the floating view switcher and Settings buttons larger targets. Show the Home layout while it loads, offer Try again or Pair again after Hub errors, and lead Status with a summary.
- Group Settings like the desktop with section icons and an optional JetBrains Mono font. The system font is the default.
- Show the selected activity day in Home's Trend date row and smooth the trend curve. Space out names and details, add search icons, and show the full outline around today's heatmap cell.
- Use consistent tool colours across the app and both widgets. Add a tool share bar in Tools, each project's tool mix in Projects, and device marks and late-sync highlighting in Devices.
- Add a seven-day chart to the Usage widget's Overview size.

## v0.109.0 r1 — 2026-12-13

- Show subscription plan history, custom service and account names, and credited top-ups.
- Decode live usage directly from completed updates and keep the saved snapshot for offline viewing.

## v0.108.0 r1 — 2026-12-07

- Show the reported Codex top-up balance in Home and Limits.
- Show an exhausted Antigravity five-hour quota when the same weekly quota blocks it.

## v0.107.0 r1 — 2026-12-06

- Show the reported Antigravity plan when there is no shared plan label.
- Verify that headless daily sync preserves Today and Month session and project usage.

## v0.106.0 r1 — 2026-12-05

- Verify restored Volcengine Agent Plan and Coding Plan quotas with desktop v0.106.0.
- Show the confirmed credit-cycle reset for Alibaba Team while keeping the remaining quota visible.

## v0.105.0 r1 — 2026-12-04

- Restore MiniMax International service status using the official Atom feed.
- Verify Android compatibility with desktop v0.105.0.

## v0.104.0 r1 — 2026-12-03

- Show shared Antigravity CLI plan labels from desktop v0.104.0.
- Verify Devin usage, Gemini 4 model names, and Mistral Vibe reasoning and day totals.

## v0.103.0 r1 — 2026-12-02

- Label unavailable Antigravity CLI readings in Home and Limits while retaining the last value.
- Verify per-device quotas and consolidated signed-out status with desktop v0.103.0.

## v0.102.1 r1 — 2026-12-01

- Verify resumed Goose usage by call date and the Hub's scoped title cleanup with desktop v0.102.1.

## v0.102.0 r1 — 2026-11-30

- Search Models by displayed name while keeping the selected period’s totals.
- Verify Claude turn status and Mistral Vibe readings against desktop v0.102.0.

## v0.101.0 r1 — 2026-11-29

- Show the selected tool’s token subtotal, estimated cost and share in Sessions.
- Flag incomplete project details in Projects → Total.
- Verify Hermes Agent grouping and live model timing against desktop v0.101.0.

## v0.100.1 r1 — 2026-11-28

- See a tool’s share of known estimated cost and its reported token breakdown when opening it from Tools.
- See the longest recorded activity streak alongside the current streak in Trends.

## v0.100.0 r1 — 2026-11-28

- Show Antigravity context when a recent Hub reading is available.
- Preview and share a seven-day usage report from Trends.
- Save multiple Hubs and switch without re-entering credentials.
- Opt in to low-quota and reset notifications during existing refreshes.

## v0.99.0 r1 — 2026-11-26

- Use fresh Antigravity activity from the Hub in Home and Sessions.
- Verify T3 Code session grouping and the activity calendar after compact uploads.

## v0.98.0 r1 — 2026-11-25

- Give Settings larger card headers with icons and a separate line for current values.
- Use project names for untitled session rows when session titles are shown.
- Verify desktop v0.98.0 Node and Worker stats when a desktop publishes a fixed-range revision.

## v0.97.0 r1 — 2026-11-23

- Sort Sessions by newest activity or most tokens.
- Show Standard and Select Notion AI credits as separate pools.
- Identify built-in and standalone Node Hubs in Settings.

## v0.95.1 r1 — 2026-11-21

- Show Junie and OpenCodeReview with their desktop names and icons.
- Distinguish Qoder CN in Limits and verify separate Qoder and GLM Team quota rows.
- Verify context readings for recent Grok Build, WorkBuddy, and CatPaw sessions.

## v0.94.0 r1 — 2026-11-19

- Show shared account names on Home and Limits, and follow the desktop account order within each provider on Limits.
- Distinguish Alibaba Cloud's Bailian and Model Studio plans and label OpenCode Go and Zen quotas.

## v0.93.1 r1 — 2026-11-16

- Verify desktop v0.93.1 usage grouped by parent project across linked Git worktrees.

## v0.93.0 r1 — 2026-11-15

- Show international Qoder and Qoder CN as separate tools with their own usage and sessions.
- Verify that Android can read the replacement Worker’s snapshot after the old stream closes.

## v0.92.0 r1 — 2026-11-13

- Show Copilot account quotas and sign-in status in separate rows.
- Show DeepSeek Search and Fetch fees in their reported currency when available.
- Verify the released Hub’s revisioned recovery after stream backpressure.

## v0.91.0 r1 — 2026-11-11

- Add AUD, CAD, CHF, GBP and SGD to Display currency.
- Show subscription and top-up amounts with two decimals for currencies that use cents, and whole units for JPY and KRW.
- Label Cursor’s included quota Weekly or Monthly in Home, Limits and display settings.

## v0.90.0 r1 — 2026-11-10

- Show Hark daily and monthly quotas, with reported top-up spend on a separate line.
- Keep Qoder personal and team credits and their reset times separate.
- Show lifetime active days in Home when the Hub confirms complete history.
- Use the Thinking Machines mark for Inkling models.

## v0.89.0 r1 — 2026-11-10

- Show the last-used model reported for Codex and Claude in Home and Sessions,
  including the latest main continuation in a grouped conversation.
- Display Gemini CLI usage under its desktop name with the reported reasoning
  tokens included in the Hub's totals.

## v0.88.0 r2 — 2026-11-08

- Show the native Live status chip on eligible unlocked Samsung phones running Android 17 or newer.
- Keep Token Monitor's name, icon and Stop action in the expanded card.
- Use the ordinary notification while locked and when promotion is unavailable or disabled.
- Recheck the card on screen and notification-setting changes without extending Live or requesting more Hub data.

## v0.88.0 r1 — 2026-11-08

- Show Mistral Vibe, Prime Agent and Jcode with their desktop names.
- Display Mistral allowances and credit balances.
- Separate MiniMax Code points and plan quotas from API billing and spend.

- Follow desktop model aliases and grouping in model/session displays and saved widget Breakdown rows.
- Keep saved data visible during reconnects and wait three seconds before showing a stable reconnect notice.
  Certificate, route, permission and other lasting errors keep their specific message.
- Retry a failed desktop model-name read on a later update instead of keeping raw names until the app restarts.
- Lead the Live notification with active conversations, then critical quota, then usage, with bounded observation grace between polls.
- Declare Android’s required Live promotion permission and request promotion only for explicit Live sessions on supported versions.

## v0.87.0 r1 — 2026-11-06

- Display OpenDesign's reported session and weekly allowances in Limits.
- Add public Status entries for OpenCode, Factory Droid, Kimi, Copilot, Zed, Devin and both MiniMax regions. Copilot reflects its own components.
- Verify that desktop delta uploads preserve zero totals and history corrections in Node Hub and Worker reads.

## v0.86.0 r1 — 2026-11-04

- Updated desktop compatibility to v0.86.0.
- Switched DeepSeek status to the official incident feed; invalid feeds show Unknown rather than healthy.
- Checked Command Code billing periods through the released Node Hub and Worker.
- Kept desktop quota history on desktop and retained Sessions filtering, hardware hints, languages and widgets.

## v0.85.0 r1 — 2026-11-03

- Updated desktop compatibility to v0.85.0.
- Added a Sessions tool filter that preserves grouped conversations, search and period totals.
- Displayed reported device hardware hints on Devices and Home, with safe defaults for older Hubs.
- Corrected grouped-session search to exclude locally hidden titles; verified restored Claude titles and sharing consent.
- Retained existing widgets, networking, languages and startup safeguards.

## v0.84.1 r1 — 2026-11-02

- Updated desktop compatibility to v0.84.1.
- Checked restored Kiro quota readings, narrow CLI fallbacks and unavailable/zero values through the released Node Hub and Worker.
- Added Copilot Home/Limits checks for absent reset dates and finite Premium resets.
- Retained Manus/Muse support, existing widgets, languages and startup safeguards.

## v0.84.0 r1 — 2026-11-01

- Updated desktop compatibility to v0.84.0.
- Added the Manus mark and verified daily/monthly allowances and spendable credits, including zero, negative, missing and expired readings.
- Separated Muse web quotas from Muse Code device observations on Home, Limits and widgets, with stable web row state across reporting devices.
- Preserved Muse's reported additional-token text alongside the underlying USD balance, without treating rounded website labels as measured usage.
- Verified the corrected throughput counters through the released Node Hub and Worker. The collector correction remains on desktop.
- Retained the v0.83.0 r2 startup safeguards and existing widget geometry, languages and animations.

## v0.83.0 r2 — 2026-10-31

- Extended the opt-in startup diagnostics to lifecycle, connection runs and retry waits.
- Reduced the first plain-HTTP Tailscale health connection timeout to two seconds when a permitted plain-HTTP Home fallback and physical Wi-Fi/Ethernet are available. Mobile-only, HTTPS, later retry and body-read budgets retain their existing values.
- Checked matched diagnostic builds on my phone after unplugged idle waits: both refreshed over Tailscale in about 1.1 seconds. The original stalled connection did not recur; #115 remains open.

## v0.83.0 r1 — 2026-10-31

- Updated desktop compatibility to v0.83.0.
- Displayed Claude's reported Max/Ultra plan labels and verified weekly-only quotas, including zero and missing values.
- Verified Trae CN credit summaries, expired sessions and credential stripping through the released Node Hub and Worker.

- Added an off-by-default diagnostic build option for private Hub request timings.
- Overlapped the initial dashboard's independent reads, with at most two requests after verifying the Hub identity. All responses still finish before publishing fresh data.
- Kept the existing route protections, layouts, animations, update frequency and widget polling.

## v0.82.0 r1 — 2026-10-30

- Updated desktop compatibility to v0.82.0.
- Removed unsupported Codex cache-expiry estimates, including older cached readings.
- Retained cache-hit usage, speed and Claude tier estimates.
- Verified corrected archive totals and observed model breakdowns, including lower/zero corrections and missing evidence.
- Preserved the v0.81.0 r2 security fixes and existing display features.

## v0.81.0 r2 — 2026-10-29

- I hardened private Hub routing: HTTP requests and discovery bypass system proxies; Tailscale admission uses VPN link addresses, and private DNS/IPv6 checks fail closed.
- Bounded stream JSON nesting and retained reconnect backoff when a stream drops after its opening snapshot.
- Counted complete stream frames by received size, with incremental delta/freshness accounting.
- Skipped ineligible periodic widget jobs before pairing/cache work, recorded deadline failures, and completed successful reads before delayed cache persistence.
- Sent the app User-Agent on currency requests. Layouts, animations, update frequency and desktop compatibility stay unchanged.
- Checked the exact signed r2 APK on my phone: in-place upgrade retention, Pages redraw before opening, dashboard and Widget Live/Stop over Tailscale and home Wi-Fi, forced periodic refresh and offline recovery. Restored settings, removed the helper and turned debugging off. Comparable battery savings remain unmeasured; #94 stays open for broader feature checks.

## v0.81.0 r1 — 2026-10-29

- Updated desktop compatibility to v0.81.0.
- Added ordered v4 live updates with revision checks, freshness clocks and complete-snapshot recovery.
- Displayed Codex/Claude reasoning effort and personal Volcengine quota labels.
- Verified Codex price-tier labels and retained earlier Android features and languages.
- Included the merged Gradle, serialization and contract-tool dependency updates.

## v0.80.0 r1 — 2026-10-26

- I updated compatibility to desktop v0.80.0, including Muse Code quotas,
  Ollama credit balances and multiple Claude Web accounts.
- Kept Muse observations separate by device and retained Ollama plan labels.
  Included/purchased credits and monthly spend show their reported money values.
- Retained the twelve languages, payments, display controls, currencies,
  diagnostics and optional live rates from v0.79.0 r2.

## v0.79.0 r2 — 2026-10-26

- I added payment details and dated top-up ledgers, with separate recurring
  subscription intervals, renewal/end dates, account binding and notes.
- Added provider reset credits, grant/expiry explanations and token summaries.
- Added local tool hide/pin/order and provider/quota-window visibility controls.
- Added nine usage display currencies with cached automatic or manual rates;
  provider-native balances and recorded payments are preserved.
- Added preview, copy and share for a redacted diagnostic report.
- Added optional recent aggregate/per-model output speed and token burn,
  starting Off and using the existing dashboard update frequency.
- Added twelve app/widget languages, including Simplified/Traditional Chinese,
  Spanish, Hindi, Gujarati, Bengali, Tamil and Telugu, alongside English,
  Korean, Japanese and Brazilian Portuguese.
- Expanded emulator checks and documentation. Physical-phone follow-up is
  tracked separately in #94; this release was not phone-tested.

## v0.79.0 r1 — 2026-10-25

- I added the OmO Native label and cyan tool colour, separate from Pi and Oh My Pi.
- Checked desktop v0.79.0 OpenCode Console quotas and Zen balances, including
  unknown resets, missing windows, real zero and negative balances, and partial
  source failures. Android continues to read these values from the Hub.
- Retained optional HTTPS, background widget refresh and the r5 Tailscale
  Wi-Fi-only fix. Widget layouts and connection ownership are unchanged.

## v0.78.0 r5 — 2026-10-24

- I made **Wi-Fi only** for background widget refresh follow the network under
  Tailscale. Android can treat a VPN as metered even on home Wi-Fi, which could
  stop the job from ever running. The job now asks Android for any network, and
  each run checks the Wi-Fi underneath before and during its requests. This
  release was not phone-tested.

## v0.78.0 r4 — 2026-10-24

- I added optional background widget refresh at 30 or 60 minutes, starting Off
  with Wi-Fi only enabled. Runs yield to foreground activity and retain stale
  data on failure. An overnight preview phone check completed eight runs;
  I did not measure a matching battery baseline.

## v0.78.0 r3 — 2026-10-23

- I added confirmation before turning off internet access for a saved internet Hub.
  Cancel, Back and outside taps preserve the pairing. Private routes and initial
  pairing keep the plain toggle. This small UI change was not phone-tested.

## v0.78.0 r2 — 2026-10-23

- I added an off-by-default internet HTTPS Hub route, with Tailscale still recommended.
- I kept public HTTP blocked at saving, route and request boundaries, limited internet
  targets to public DNS names, and added clear TLS errors and a Hub-secret warning.
- I checked the pinned Cloudflare Worker locally alongside the Node Hub and added
  synthetic fixtures, consent migration tests and local HTTPS fixture tooling.
- I prepared the README, pairing, security, protocol and widget documentation.
- I verified HTTPS snapshots, freshness and changed stats on my phone over cellular.
- I checked the signed upgrade from r1: pairing survived and Tailscale/home Wi-Fi connected.

Android releases use the desktop protocol version plus an Android revision.
Unreleased work stays under **Next release** until its signed APK is published.

## v0.78.0 r1 — 2026-10-23

- I checked Android against desktop v0.78.0 and added released-Hub coverage for
  ZCode titles, subagent/workflow grouping and separate fork/side-chat rows.
- I verified that titles stay private by default, follow desktop consent and
  disappear on revocation. Android's local title preference still hides them.
- I retained the v0.77.0 r2 performance fixes, five-second complete-update limit,
  widget layouts, animations and existing read-only network behavior.

## v0.77.0 r2 — 2026-10-21

- While a coding session is active the Hub sends a complete update every few
  seconds. I limited the dashboard to at most one complete update every five
  seconds, always ending on the newest. This reduces decoding and redraw work
  on the phone; the Hub still sends every update.
- Desktop compatibility stays at v0.77.0. After release I checked the in-app
  update from r1 on my phone; the Pages widget redrew without opening the app.

## v0.77.0 r1 — 2026-10-21

- I updated the desktop baseline to v0.77.0 and added New API account spend
  for Today, Month, the rolling seven days and All time when reported.
- I checked separate Cline account identities and missing Cursor quotas against
  the released Hub. Missing spend stays unknown; a reported zero stays zero.
- I reduced repeated JSON conversion, moved session/history preparation and
  cache hydration off the UI thread, and reused unchanged update data.
- Dashboard instances now hold separate Live ownership, and Refresh restores
  the visible dashboard's connection without letting Settings start a stream.
- Widgets share snapshot reads and avoid duplicate Live redraws. The responsive
  chart uses its measured image size while keeping the existing layout.
- Dashboard update frequency, animations and network permissions are unchanged.
  This candidate is not phone-tested; the Pages redraw check after an in-place
  install is still pending.

## v0.76.0 r1 — 2026-10-20

- I updated the desktop baseline to v0.76.0, including the changes in v0.74.0
  and v0.75.0, and merged the Compose compiler 2.4.21 patch.
- I added separate 1–50 Home list counts for Tools, Models, Sessions and
  Devices, preserving saved layouts and the existing Android defaults.
- Expanded projects can switch between Tools and Models. Missing model
  attribution stays Unknown model rather than an estimated split.
- Antigravity subagents group under their conversation. Grok Bot records need
  an explicit open turn before recent usage can appear Running.
- I checked Argon quotas, missing versus exhausted readings, Grok reasoning
  totals and classified history zeros against the released desktop code.
- I kept the widget layout, digit roll, network rules and updater unchanged.

## v0.73.0 r1 — 2026-10-16

- I updated the desktop baseline to v0.73.0 and checked Cursor's current-period
  quotas, matched timing counters and corrected zero usage against the released Hub.
- I hide Oh My Pi's unsupported leading title icon while keeping its title code,
  text and stored record intact.
- Claude Desktop usage remains under Claude, and Windows Goose usage keeps its
  Goose label. Collection and transcript details stay on desktop.
- I kept the widget design, network rules, digit roll and on-demand updater unchanged.

## v0.72.0 r1 — 2026-10-16

- I updated the desktop baseline to v0.72.0 and checked Cursor's included
  weekly/monthly usage and optional prepaid balance against the released Hub.
- I calculate grouped-session cache hit and output speed from summed counters,
  show the combined message count, and use the latest member's activity time.
  Continuations keep their subagent label when their parent is outside the list.
- I kept widget layouts, digit roll, network route rules and on-demand Android
  updates unchanged. Desktop update and transcript changes stay on desktop.

## v0.71.0 r1 — 2026-10-14

- I updated the desktop baseline to v0.71.0 and added fixtures and released-Hub
  checks for Goose, Notion AI allowances and separate WorkBuddy accounts.
- I added the Goose and Notion marks and desktop labels. Notion's Rolling and
  Monthly windows use the existing quota display without merging workspaces.
- I kept digit roll, session grouping, route rules and widget layouts unchanged.

## v0.70.0 r1 — 2026-10-14

- Follow desktop v0.70.0 with pinned-source contract checks and synthetic
  endpoint/stream fixtures, retaining earlier compatibility tests.
- Roll token totals the way the desktop now does: each changed digit rolls in
  while unchanged leading digits stay put, on the Home total and in breakdown
  rows. Settings → Appearance has a new Token number animation choice, Digit
  roll (the default) or Count up (the previous behavior). Reduce motion still
  turns animation off. The roll keeps the desktop's timing, scale and fade but
  not its brief blur.
- Show CatPaw sessions and usage under the desktop's CatPaw name.
- Show a MiniMax pay-as-you-go key's CNY or USD balance in Limits with the
  desktop's full balance bar, and name the MiniMax plan (Token Plan or
  Pay-as-you-go).
- Print balances and spend with a `¥` or `$` symbol and two decimals, as the
  desktop does, so a MiMo wallet now reads `¥42.00` instead of `CNY 42`.
- Skip session grouping work on large session lists when no session links to
  another, matching the desktop's faster session lists.
- Keep read-only access, widgets and the release signing identity unchanged.

## v0.69.0 r1 — 2026-10-12

- Follow desktop v0.69.0 with pinned-source contract checks and synthetic
  endpoint/stream fixtures, retaining earlier compatibility tests.
- Group Codex subagents and continuation files, and T3 Code continuations and
  delegated runs, under their main session with combined usage.
- Group Cursor Grok Bot activity records, and gather Codex background reviews
  as Codex Auto Review.
- Show "Waiting for you" in Home and Sessions for Claude Code and Codex
  sessions that are waiting on a reply or approval.
- Keep read-only access, widgets and the release signing identity unchanged.

## v0.68.0 r2 — 2026-10-11

- Keep the Hub secret on the network its address belongs to: Tailscale only
  while a VPN is up, the home address only on Wi-Fi, Ethernet or a VPN, never
  directly over mobile data. Private names must resolve to private addresses,
  and Find searches only Wi-Fi.
- Line the Pages widget's touch targets up with the drawn card at every size
  and orientation, show every status word in full, draw the card off the main
  thread and stop refused widget updates from crashing the app.
- End Live when the Hub rejects the secret, start a fresh hour after an expiry
  during sleep, and satisfy Android's foreground-start rule in every path.
- File live totals under the desktop's day across time zones, skip oversized
  optional endpoints instead of failing, reuse decoded history between live
  updates and ignore non-finite numbers.
- Keep the selected period across rotation, darken light-theme warning text,
  round quota percentages the same way everywhere, roll compact totals over
  cleanly and fix a crash on duplicate limit rows.

## v0.68.0 r1 — 2026-10-08

- Follow desktop v0.68.0 with pinned-source contract checks and synthetic
  endpoint/stream fixtures, retaining earlier compatibility tests.
- Show reported unpriced tokens alongside known costs across totals, breakdowns,
  projects, sessions and history. Widget cost slots use a compact uncertainty
  marker with the count in their accessibility descriptions.
- Label Codex Dots sessions as observed-only rather than complete history.
- Keep collection on desktop, with no new permissions, background work or
  changes to widget coordinates and type sizes.

## v0.67.0 r1 — 2026-10-06

- Follow desktop v0.67.0 with pinned-source contract checks and synthetic
  endpoint/stream fixtures, retaining older compatibility coverage.
- Accept TM2 chart-color codes while preserving TM1, preset appearance and
  vendor colors. Custom chart colors reach Trends and both widget providers.
- Separate MiMo Console and Desktop Membership rows, keep wallet balances in
  native currency, and distinguish tracked daily/weekly spend from provider totals.
- Verify default title stripping, opt-in titles, revocation and transcript
  exclusion against the released Hub. Android remains read-only.

The r2 Wi-Fi recovery, bounded widget sessions, fixed widget geometry and
existing signing identity are retained.

## v0.66.0 r2 — 2026-10-04

- Request Android 17 local-network access when connecting or searching over
  home Wi-Fi, with recovery after denial and Tailscale available independently.
- Test and save a changed home address using the stored pairing secret. A
  discovered address is not saved until that check succeeds.
- Enforce the widget Live deadline across device sleep and between requests;
  show reconnecting and saved-data age in its notification.
- Preserve unattributed usage and missing calendar days in Trends. Search
  visible session titles, identifiers and tool names, with clearer empty states.
- Add selected-control and chart semantics, page-specific widget summaries,
  and consistent quota urgency across Home and Limits.
- Avoid decoding the complete stats response twice on live updates while
  retaining previously received device history.
- Add a contract check against pinned released Hub source, synthetic performance
  baselines, Android 17 coverage, and exact-commit release checks.

The desktop baseline stays v0.66.0. Widget geometry and the existing release
signing identity are retained.

## v0.66.0 r1 — 2026-10-04

- Follow desktop v0.66.0 with synthetic fixtures for every Hub read endpoint,
  complete/freshness stream events and retained earlier compatibility tests.
- Recognize MiniMax Code as `mcode`, using its display label and MiniMax mark
  across the existing app and widget surfaces, separate from MiniMax limits.
- Preserve desktop-supplied costs in current usage and history, including
  custom-pricing corrections; no Android-side pricing or collection is added.
- Keep the widget geometry, private read-only connection, bounded Live behavior
  and release signing identity unchanged.

## v0.65.0 r1 — 2026-10-02

- Follow desktop v0.65.0 with versioned fixtures for every Hub read endpoint and
  complete/freshness stream events; retain earlier protocol regressions.
- Add fx's lowercase label and upstream mark.
- Show session-average generation speed, cache-hit percentage and optional
  prompt-cache estimates in Home and Sessions when reported.
- Add a local **Show session titles** setting. Hiding titles changes display
  only; the snapshot cache may still contain them.
- Keep the Pages widget layout, private read-only connection, release signing
  identity and bounded Live behavior unchanged.

## v0.64.0 r1 — 2026-09-30

- Match the released desktop v0.64.0 Hub with new synthetic endpoint and stream
  fixtures, retaining earlier compatibility tests.
- Add Muse Code's label and mark and read StepFun's optional plan name alongside
  its Coding and Token Plan windows.
- Add recent/running sessions to Home, with reported titles and recent context.
  New installs show Sessions by default; existing saved Home layouts stay intact.
- Keep archived/deleted sessions idle. Preserve Grok Build titles, Codex plan
  labels, and OpenRouter's normalized resetting allowance.
- Keep session rows distinct when different tools report the same session ID.
- Leave the Pages widget geometry, signing identity, private read-only Hub access,
  and bounded Live behavior unchanged.

## v0.63.1 r1 — 2026-09-28

- Verify the desktop v0.63.1 Hub contract with sanitized fixtures for all five
  read endpoints, a complete stream event, and a freshness update.
- Preserve Cursor's canonical `cursor-auto` model across totals, sessions, and
  history, plus the reasoning-inclusive ZCode and OpenCode counters reported by
  the desktop. No Android-side usage collection or widget layout change.
- Keep daily output and cache totals when a matching sparse history preview
  follows the full Hub history response; changed days cannot reuse stale totals.

## v0.63.0 r1 — 2026-09-27

- Verify the desktop v0.63.0 Hub read contract with sanitized examples for all
  five endpoints, complete stream delivery, and freshness-only updates.
- Show a reported Cursor conversation title in Sessions while retaining the
  client/model fallback for older or untitled sessions. No transcript bodies are
  requested or synchronized by the Android app.
- Keep the four-page widget layout and background-work behavior unchanged.

## v0.62.0 r1 — 2026-09-24

- Add an on-demand update check in Settings for published Android releases.
- Verify a downloaded APK's size, SHA-256, package, version, and signing
  certificate before handing it to Android's installer for user confirmation.
- Include a machine-readable update manifest in future release assets.
- Verify the v0.62.0 Hub contract with a new sanitized fixture for all read
  endpoints and stream events. Keep Pi and Oh My Pi usage distinct, show
  TypeSafe's plan and balance, and retain Devin's reported plan.

## v0.61.0 r1 — 2026-09-23

- Verify every Android read endpoint against desktop Token Monitor v0.61.0 and
  add a sanitized full-endpoint fixture while retaining the v0.54.0 through
  v0.60.0 compatibility cases.
- Recognize the canonical Xiaomi MiMo and Devin clients, the Cline and Devin
  limit providers, GitHub Copilot, and the desktop's current provider names.
- Add the upstream Cline and Devin marks and keep older MiMo client IDs readable
  after the desktop's normalization to `mimo`.
- Preserve the r7 Pages widget geometry and type scale; this compatibility
  release changes data identity and presentation only.

## v0.60.0 r7 — 2026-09-22

- Give both dense Breakdown columns one two-line row with room between the
  lines: name and share, then tokens and cost, then the bar. Rows line up
  across the divider and nothing touches its neighbour.
- Center the app icon, the Limits provider marks and the Breakdown vendor
  marks on the text lines beside them instead of on the first line alone.
- Show today's cost in the Activity stat slot when the Hub reports no message
  count for the day, instead of a false "0 messages".
- Give the common one-tool/one-model Breakdown state a dedicated feature
  layout with large, aligned token and share figures, explicit captions, and
  full-width bars. Dense multi-row data keeps the compact table layout.

- Verify the desktop Token Monitor v0.60.0 Hub contract while retaining the
  v0.54.0, v0.55.0, and v0.56.0 compatibility fixtures.
- Negotiate stream protocol v2 and merge lightweight freshness events into the
  last complete snapshot without dropping periods, limits, devices, or history.
- Show a session as Running, Finished, or Idle from the new tri-state turn signal,
  and show recent context-window use when both token values are available.
- Recognize the current Factory credit/allowance limit shapes and add Qwen,
  NVIDIA, and StepFun provider presentation without changing the read-only boundary.
- Rebuild the four widget pages on one measured grid written down in
  `docs/WIDGET_SPEC.md`. Every position and type size now comes from that
  specification, the card scales as one picture to any launcher size, and the
  Overview stats, Limits cells, Breakdown rows and Activity charts match the
  approved concept cards instead of colliding.
- Bundle a Latin subset of JetBrains Mono for the widget pages so Samsung
  launchers, which substitute their own monospace face, render the same card
  the emulator does. Figures keep the system sans-serif with tabular numerals.
- Group the Limits page by provider, each with its two tightest windows, and
  draw bars, the seven-day chart and the heatmap as vectors on the card instead
  of scaled bitmaps.
- Render the card at the launcher's display density instead of enlarging a
  560-pixel raster. Type, icons, borders, and charts stay sharp on high-density
  Samsung launchers while remaining inside Android's widget bitmap budget.
- Fix eleven imported vendor logos whose SVG arc flags Android's path parser
  rejects. Drawing a Qwen, Gemini, Meta, Cohere, Kimi, MiniMax, Doubao, Hunyuan,
  OpenRouter, xAI or Xiaomi mark in the widget crashed the render.
- Render the widget gallery and the widget design test from the dense showcase
  fixture rather than a two-row protocol sample, so emulator evidence shows the
  card at real density.
- Split stream delivery and session display rules into focused modules so future
  desktop upgrades remain fixture-and-adapter work instead of screen rewrites.

## v0.56.0 — September 13, 2026

### r4

- Verify protocol compatibility with desktop Token Monitor v0.56.0, including
  typed reset/expiry boundaries and background-review session metadata. Older
  v0.54.0 and v0.55.0 Hub responses remain supported.
- Add a separate medium/large pages widget with Overview, Limits, Breakdown,
  and Activity backed by one cached snapshot. The launcher receives one fixed
  1.82:1 card instead of a collection, preventing One UI from shrinking and
  fanning the pages.
- Add accessible left and right edge controls plus four page dots. Changing a
  page is local and adds no timer, network request, or background work.
- Use one shared typography scale across all four pages. Only the headline token
  total is intentionally larger; long provider and model names truncate instead
  of forcing smaller text.
- Replace the generic deck picker art with a fixed, populated preview that uses
  the same wide proportions and information hierarchy as the installed widget.
- Replace the widget refresh text glyph with a vector icon in a transparent
  48 dp touch target while retaining the existing five responsive widget sizes.
- Keep immediate streaming while the dashboard is open, and use a lighter
  30-second stats refresh during an explicit widget Live session.
- Repost the Live notification only when its visible content changes.
- Finish queued snapshot saves and cache clears before repository shutdown.

## v0.54.0 — September 8, 2026

### r20

- Use the overview widget layout at Samsung's common 4×2 height, with responsive
  tool and limit detail as space permits.

### r19

- Show current usage and the tightest provider windows in the Live notification.
- Request Android 16 notification promotion and declare lock-screen widget
  eligibility where the launcher supports it.

### r18

- Replace the widget button row with compact Refresh and Live controls.
- Add responsive message, active-time, streak, tool-share, quota-window, and
  seven-day details using data already present in the saved snapshot.

### r17

- Label the active Tailscale, home Wi-Fi, or private-network route.
- Add a setting that follows the phone's light and dark mode.
- Distinguish same-named limit windows by their period on Home, Limits, and widgets.

### r14

- Reduce the visual weight of widget controls while preserving 48 dp touch targets.
- Correct README hero and gallery alignment.

### r13

- Redesign all widget sizes with dashboard typography, sharp size-aware charts,
  responsive spacing, full counters, Refresh, and bounded one-hour Live mode.
- Add tool-filtered model pages, heatmap day details, usage search, completed-period
  comparisons, and denser dashboard lists.
- Improve stream cancellation, snapshot recovery, retained device history, and
  shared repository ownership between the dashboard and widget service.
- Split the Compose interface into focused screen and shared-component files.

## v0.54.0 — September 7, 2026

### r5

- Open activity-heatmap days to show their date, tokens, and cost.

### r4

- Add interface themes, desktop theme codes, live indicators, and tool-icon
  preferences.

### r3

- Make Settings sections expand one at a time.
