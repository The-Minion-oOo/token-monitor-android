# Validation

I keep one record for each release. Emulator results and phone checks describe
the builds and scenarios they name; neither establishes battery savings.

## Current release: v0.118.0 r1

I published source `5a0167c7f88035341d9888f5326cba825117abe6` with [compatibility PR #384](https://github.com/The-Minion-oOo/token-monitor-android/pull/384) and the pairing work of [#209](https://github.com/The-Minion-oOo/token-monitor-android/pull/209), [#214](https://github.com/The-Minion-oOo/token-monitor-android/pull/214), [#382](https://github.com/The-Minion-oOo/token-monitor-android/pull/382), [#386](https://github.com/The-Minion-oOo/token-monitor-android/pull/386) and [#388](https://github.com/The-Minion-oOo/token-monitor-android/pull/388).
Desktop v0.118.0 is pinned at `4f931b9b37fb373cf59f2503b3fd024201ade713`.
All five required jobs passed on the tagged commit.
[Build](https://github.com/The-Minion-oOo/token-monitor-android/actions/runs/53087594850) · [API 36, 37 and 26](https://github.com/The-Minion-oOo/token-monitor-android/actions/runs/53087594918) ·
[Hub and Worker contract](https://github.com/The-Minion-oOo/token-monitor-android/actions/runs/53087594866).

The checks cover 739 JVM tests, 239 interactions each on API 36 and 37, lint, and
debug and optimized release builds. I paired the app on an emulator with the
released v0.118.0 Node Hub and with a Rust Hub, and logged every request: the
phone label goes only beside the secret, and never with the public health check.

In a test build on my phone I scanned a real code from Token Monitor for Rust and
read its Hub over home Wi-Fi and over Tailscale on mobile data. When I gave the
computer another home address and its old one back, the app followed both times.
The desktop app v0.118.0 showed the same totals as the phone on both networks.

I installed the signed APK over v0.117.0 r1 on an Android 17 emulator. The saved
pairing, the Hub's name and the Calm light theme carried over. In that signed
build I paired from a picture of a code with two addresses, opened the camera
scanner, and saw that the camera closes with it. After
publishing, v0.117.0 r1 offered this update with its notes under App updates.

| Release asset | Value |
| --- | --- |
| APK | `token-monitor-android-v0.118.0-r1.apk` |
| Package and version code | `io.github.theminionooo.tokenmonitor` · `1180001` |
| Size | 5,052,362 bytes |
| APK SHA-256 | `4f8196d554fa00fd767a6e6f2dc5b530be09f91913b08ae870b4d4a3cbcacfd2` |
| Signing certificate SHA-256 | `eed5a820371ac158c038e5a55243b2e4e7f10ffdf764963b2808d152d3821c2c` |

The draft and public downloads matched the signed APK, checksum and update
manifest. GitHub serves [Android v0.118.0 r1](https://github.com/The-Minion-oOo/token-monitor-android/releases/tag/android-v0.118.0-r1) as Latest.

## Release checks and limits

Every release requires the `build`, `interaction-api36`, `interaction-api37`,
`optimized-api26` and `contract` jobs on the exact tagged main commit, plus the
local signing and bundle checks in [Releasing](RELEASING.md). The contract uses
isolated synthetic data and the actual pinned Node Hub and Worker. No private
Hub or provider account is used by CI.

API 26 covers optimized installation, launch and resume, rather than the full
interaction suite. Emulator timings measure their fixture workload; they do not
measure phone battery, VPN handover, One UI rendering or full cold-start latency.
Phone results apply only to the named build and scenario. See
[Development](DEVELOPMENT.md) for the test matrix and synthetic measurements.

## Release history

Each row is a published release. The phone column says whether I installed that
build on my phone. Builds before v0.60.0 r7 are recorded in the
[changelog](../CHANGELOG.md). v0.60.0 r5 and r6 were unpublished candidates.

| Release | Date | Desktop baseline | Main checks | Phone check |
| --- | --- | --- | --- | --- |
| v0.118.0 r1 | 2027-01-01 | v0.118.0 | QR pairing with one or two addresses, a Hub at a new address, phone label, storage, Vercel limits. 739 JVM, 239 per API 36 and 37, optimized API 26, signed API 37 upgrade | Pairing by camera, both networks and both desktop apps, in a test build |
| v0.117.0 r1 | 2026-12-30 | v0.117.0 | System status, Rank trends, recap video, tidier widgets. 699 JVM, 227 per API 36 and 37, optimized API 26, signed API 37 upgrade | Rank trends and recap video, in a test build |
| v0.116.0 r1 | 2026-12-29 | v0.116.0 | Subagents in Live Flow, T3 Code work from another device, new icon, corrected widget figures. 683 JVM, 218 per API 36 and 37, optimized API 26, signed API 37 upgrade | No |
| v0.115.0 r2 | 2026-12-27 | v0.115.0 | Calm dark and Calm light themes in place of Colorful. 666 JVM, 214 per API 36 and 37, optimized API 26, signed API 37 upgrade | No |
| v0.115.0 r1 | 2026-12-27 | v0.115.0 | Live Flow, leaderboard view, subscription summary, in-app release notes and one popup style. 660 JVM, 213 per API 36 and 37, optimized API 26, signed API 37 upgrade | No |
| v0.114.0 r2 | 2026-12-25 | v0.114.0 | Recap, a 3D story of a year or a month. 610 JVM, 203 per API 36 and 37, optimized API 26, signed API 37 upgrade | No |
| v0.114.0 r1 | 2026-12-24 | v0.114.0 | WorkBuddy credit packages, range details from a sleeping desktop, LongCat and Gemini CLI icons. 598 JVM, 198 per API 36 and 37, signed API 26 and 37 upgrades | No |
| v0.113.0 r1 | 2026-12-23 | v0.113.0 | Muse Web quota, full labels at large text sizes and consistent shares. 594 JVM, 198 per API 36 and 37, optimized API 26 | Signed upgrade, Tailscale pairing and widget preferences confirmed |
| v0.112.0 r1 | 2026-12-23 | v0.112.0 | Rolling ranges, widget reading times and Home Wi-Fi prompts. 586 JVM, 196 per API 36 and 37, optimized API 26 | Signed upgrade, Home Wi-Fi pairing and widget preferences confirmed |
| v0.111.0 r1 | 2026-12-21 | v0.111.0 | Aligned Home counts, Antigravity reset and Muse rows. 580 JVM, 191 per API 36 and 37, signed API 26 upgrade | In-app upgrade, saved Home Wi-Fi pairing and Home alignment confirmed after publication |
| v0.110.0 r4 | 2026-12-20 | v0.110.0 | Ollama model details and exact range reads. 578 JVM, 190 per API 36 and 37, signed API 26 upgrade | Signed in-place update confirmed |
| v0.110.0 r3 | 2026-12-19 | v0.110.0 | Matching Ollama rows, combined Codex cost, stock Hub compatibility. 575 JVM, 190 per API 36 and 37, signed API 26 upgrade | No |
| v0.110.0 r2 | 2026-12-19 | v0.110.0 | Optional Ollama split and stock Hub fallback. 575 JVM, 190 per API 36 and 37, signed API 26 upgrade | No |
| v0.110.0 r1 | 2026-12-19 | v0.110.0 | Gemini and Hermes limits and device-local usage rollover. 573 JVM, 189 per API 36 and 37, signed API 26 upgrade | No |
| v0.109.0 r4 | 2026-12-17 | v0.109.0 | Saved-Hub recovery, Yesterday, Live and LAN widget refresh. 571 JVM, 189 per API 36 and 37, signed API 26 upgrade | Signed upgrade and LAN widget refresh after reboot |
| v0.109.0 r3 | 2026-12-15 | v0.109.0 | Dashboard polish, translations, saved-Hub protection and widget fixes. 561 JVM, 177 per API 36 and 37, signed API 26 upgrade | No |
| v0.109.0 r2 | 2026-12-13 | v0.109.0 | Dashboard and Settings polish, plus the Usage widget chart. 555 JVM, 174 per API 36 and 37, signed API 26 upgrade | Preview only |
| v0.109.0 r1 | 2026-12-13 | v0.109.0 | Version 2 subscriptions, retained stale quotas and streamlined live updates. 546 JVM, 174 per API 36 and 37, signed API 26 upgrade | No |
| v0.108.0 r1 | 2026-12-07 | v0.108.0 | Codex top-up credits and Antigravity weekly blocks. 543 JVM, 171 per API 36 and 37, signed API 26 upgrade | No |
| v0.107.0 r1 | 2026-12-06 | v0.107.0 | Headless usage sync and Antigravity plan labels. 541 JVM, 169 per API 36 and 37, signed API 26 upgrade | No |
| v0.106.0 r1 | 2026-12-05 | v0.106.0 | Volcengine personal quotas and Alibaba Team credit-cycle resets. 539 JVM, 168 per API 36 and 37, signed API 26 upgrade | No |
| v0.105.0 r1 | 2026-12-04 | v0.105.0 | MiniMax International status and desktop compatibility. 537 JVM, 167 per API 36 and 37, signed API 26 upgrade | No |
| v0.104.0 r1 | 2026-12-03 | v0.104.0 | Shared Antigravity plans, Devin usage, Gemini 4 models and dated Vibe totals. 535 JVM, 167 per API 36 and 37, signed API 26 upgrade | No |
| v0.103.0 r1 | 2026-12-02 | v0.103.0 | Antigravity CLI quotas, saved unavailable readings and signed-out status. 533 JVM, 166 per API 36 and 37, signed API 26 upgrade | No |
| v0.102.1 r1 | 2026-12-01 | v0.102.1 | Goose call dates and shared session title cleanup. 531 JVM, 165 per API 36 and 37, signed API 26 upgrade | No |
| v0.102.0 r1 | 2026-11-30 | v0.102.0 | Model search, Claude session status and Mistral Vibe compatibility. 529 JVM, 165 per API 36 and 37, signed API 26 upgrade | No |
| v0.101.0 r1 | 2026-11-29 | v0.101.0 | Sessions subtotal and project coverage notice. 527 JVM, 164 per API 36 and 37, signed API 26 upgrade | No |
| v0.100.1 r1 | 2026-11-28 | v0.100.1 | Tool spending and longest activity streak. 525 JVM, 162 per API 36 and 37, signed API 26 upgrade | No |
| v0.100.0 r1 | 2026-11-28 | v0.100.0 | Antigravity context, weekly report, Saved Hubs and quota alerts. 517 JVM, 162 per API 36 and 37, signed API 26 upgrade | Yes, in-place update and saved pairing |
| v0.99.0 r1 | 2026-11-26 | v0.99.0 | Antigravity activity and compact Hub history. 508 JVM, 156 per API 36 and 37, signed API 26 upgrade | No |
| v0.98.0 r1 | 2026-11-25 | v0.98.0 | Settings cards, untitled session labels and Hub stats with fixed-range sync. 506 JVM, 155 per API 36 and 37, signed API 26 upgrade | No |
| v0.97.0 r1 | 2026-11-23 | v0.97.0 | Sessions sort, Notion credits and Node Hub deployment. 504 JVM, 155 per API 36 and 37, signed API 26 upgrade | No |
| v0.95.1 r1 | 2026-11-21 | v0.95.1 | Junie, OpenCodeReview, session context and separate quota rows on Node and Worker. 502 JVM, 154 per API 36 and 37, signed API 26 upgrade | No |
| v0.94.0 r1 | 2026-11-19 | v0.94.0 | Shared quota accounts, order and product labels on Node and Worker. 500 JVM, 153 per API 36 and 37, signed API 26 upgrade | In-place update and saved Hub pairing |
| v0.93.1 r1 | 2026-11-16 | v0.93.1 | Git worktree Projects totals from Node and Worker. 497 JVM, 151 per API 36 and 37, signed API 26 upgrade | No |
| v0.93.0 r1 | 2026-11-15 | v0.93.0 | Qoder usage and Worker stream replacement. 495 JVM, 151 per API 36 and 37, signed API 26 upgrade | No |
| v0.92.0 r1 | 2026-11-13 | v0.92.0 | Copilot account quotas, DeepSeek fees and stream recovery. 493 JVM, 150 per API 36 and 37, signed API 26 upgrade | No |
| v0.91.0 r1 | 2026-11-11 | v0.91.0 | Display and payment currencies, Cursor quota periods. 490 JVM, 149 per API 36 and 37, signed API 26 upgrade | No |
| v0.90.0 r1 | 2026-11-10 | v0.90.0 | Hark and Qoder allowances, lifetime active days and Inkling marks. 487 JVM, 149 per API 36 and 37, signed API 26 upgrade | Updated through App updates and confirmed normal use |
| v0.89.0 r1 | 2026-11-10 | v0.89.0 | Latest session model and Gemini CLI. 484 JVM, 148 per API 36 and 37, signed API 26 upgrade | No |
| v0.88.0 r2 | 2026-11-08 | v0.88.0 | Samsung chip and lock-screen fallback; 481 JVM, 148 per API 36 and 37, signed API 26 upgrade | Signed upgrade; pairing/settings/widget, Home Wi-Fi, chip and lock-screen Stop |
| v0.88.0 r1 | 2026-11-08 | v0.88.0 | New tools, Mistral/MiniMax quotas, model names and Live status; 481 JVM, 145 per API 36 and 37, signed API 26 smoke | Signed upgrade in place; chip absent, follow-up in #146 |
| v0.87.0 r1 | 2026-11-06 | v0.87.0 | OpenDesign, expanded Status and delta-upload reads. 461 JVM, 135 per API 36 and 37, signed API 26 smoke | No |
| v0.86.0 r1 | 2026-11-04 | v0.86.0 | Official DeepSeek feed and billing contract; 457 JVM / 132 per API 36/37; optimized API 26 | In-place upgrade, Tailscale, resume, filtering and status |
| v0.85.0 r1 | 2026-11-03 | v0.85.0 | Session tool filter, hardware hints and title privacy; 443 JVM / 130 per API 36/37; optimized API 26 | Not phone-tested |
| v0.84.1 r1 | 2026-11-02 | v0.84.1 | Kiro quota recovery and Copilot reset compatibility; 428 JVM / 126 per API 36/37; optimized API 26 | Not phone-tested |
| v0.84.0 r1 | 2026-11-01 | v0.84.0 | Manus credits, Muse web/CLI products, throughput compatibility; 421 JVM / 124 per API 36/37; optimized API 26 | Not phone-tested; prior r2 phone results apply only to that build |
| v0.83.0 r2 | 2026-10-31 | v0.83.0 | Initial home fallback timeout; 409 JVM / 121 tests per API 36/37; optimized API 26 | Yes: Home Wi-Fi refresh/resume after updating, saved pairing and matching APK; Tailscale idle/failover pending |
| v0.83.0 r1 | 2026-10-31 | v0.83.0 | Claude plans/weekly-only quotas, Trae credits and bounded startup reads; 397 JVM / 112 tests per API 36/37; optimized API 26 | Final APK not phone-tested; further #115 checks deferred |
| v0.82.0 r1 | 2026-10-30 | v0.82.0 | Archive corrections/model evidence and Claude-only expiry estimates; 377 JVM / 105 tests per API 36/37; optimized API 26 | Not phone-tested; battery unmeasured |
| v0.81.0 r2 | 2026-10-29 | v0.81.0 | Hub route/stream/job hardening; 370 JVM / 103 tests per API 36/37; optimized API 26 | Yes: exact signed APK upgrade, Pages redraw, dashboard/Live/forced periodic on both routes and offline recovery; battery unmeasured |
| v0.81.0 r1 | 2026-10-29 | v0.81.0 | Ordered v4 streams, effort and personal quotas; 353 JVM / 100 tests per API 36/37; optimized API 26 | Not phone-tested; phone bandwidth/battery unmeasured |
| v0.80.0 r1 | 2026-10-26 | v0.80.0 | Muse device quotas, Ollama credits/spend, Claude accounts; 339 JVM / 98 tests per API 36/37; optimized API 26 | Not phone-tested; #94 remains open |
| v0.79.0 r2 | 2026-10-26 | v0.79.0 | Payments, provider details, local display controls, currency, diagnostics, live rates and 12 languages; 330 JVM / 95 tests per API 36/37; optimized API 26 | Not phone-tested; nonblocking #94 |
| v0.79.0 r1 | 2026-10-25 | v0.79.0 | OmO Native, OpenCode Console quotas/balances, Node/Worker contracts | No: 86-test API 36/37 suites and optimized API 26 smoke |
| v0.78.0 r5 | 2026-10-24 | v0.78.0 | Wi-Fi-only refresh follows the network under Tailscale | No: not phone-tested; unit tests cover the network cases |
| v0.78.0 r4 | 2026-10-24 | v0.78.0 | Optional background widget refresh, bounded persisted job, Wi-Fi/data controls | Yes: signed r2 upgrade; preview overnight refresh and reboot restoration |
| v0.78.0 r3 | 2026-10-23 | v0.78.0 | Confirmation before disabling a saved internet Hub | No: small UI change; emulator coverage in light/dark themes |
| v0.78.0 r2 | 2026-10-23 | v0.78.0 | Opt-in internet HTTPS, system TLS trust, Node/Worker contracts | Yes: signed r1 upgrade retained pairing; Tailscale/home fallback and synthetic cellular HTTPS/SSE |
| v0.78.0 r1 | 2026-10-23 | v0.78.0 | ZCode grouping, title consent/revocation, released Hub endpoints and stream | No |
| v0.77.0 r2 | 2026-10-21 | v0.77.0 | One complete stream update every five seconds | Yes: in-app update from r1; Pages widget redrew without opening the app |
| v0.77.0 r1 | 2026-10-21 | v0.77.0 | Dashboard JSON/UI preparation, Live ownership, shared widgets and chart sizing, New API spend | No |
| v0.76.0 r1 | 2026-10-20 | v0.76.0 | Home list counts, project model shares, Antigravity quotas and Grok Bot activity | No |
| v0.73.0 r1 | 2026-10-16 | v0.73.0 | Oh My Pi titles, Cursor current-period quotas and matched timing | No |
| v0.72.0 r1 | 2026-10-16 | v0.72.0 | Cursor unified allowances and grouped-session metrics | No |
| v0.71.0 r1 | 2026-10-14 | v0.71.0 | Goose, Notion allowances and separate WorkBuddy accounts | No |
| v0.70.0 r1 | 2026-10-14 | v0.70.0 | Digit roll, CatPaw, MiniMax pay-as-you-go balances | No |
| v0.69.0 r1 | 2026-10-12 | v0.69.0 | Session grouping, Waiting for you, live-activity clock | No |
| v0.68.0 r2 | 2026-10-11 | v0.68.0 | Route rules, Pages widget touch targets and status text, Live and parsing fixes | No |
| v0.68.0 r1 | 2026-10-08 | v0.68.0 | Unpriced-usage subtotals, Dots provenance | No |
| v0.67.0 r1 | 2026-10-06 | v0.67.0 | Separate MiMo products, CNY wallet values, custom TM2 themes | No |
| v0.66.0 r2 | 2026-10-04 | v0.66.0 | Local-network permission flows, chart controls, live-update performance | No |
| v0.66.0 r1 | 2026-10-04 | v0.66.0 | MiniMax Code usage, untitled-session fallback | Yes: in-app update from v0.65.0 kept pairing and widget |
| v0.65.0 r1 | 2026-10-02 | v0.65.0 | fx usage, session counters, cache estimates | No |
| v0.64.0 r1 | 2026-09-30 | v0.64.0 | Muse, Grok and StepFun fixtures, Home recent sessions | No |
| v0.63.1 r1 | 2026-09-28 | v0.63.1 | Model normalization, reasoning-token totals | No |
| v0.63.0 r1 | 2026-09-27 | v0.63.0 | Cursor titles, Antigravity source | No |
| v0.62.0 r1 | 2026-09-24 | v0.62.0 | pi and omp, TypeSafe and Devin fixtures, in-app updater | Yes: in-place upgrade kept pairing and widget |
| v0.61.0 r1 | 2026-09-23 | v0.61.0 | Provider and client compatibility, current desktop labels | Yes: in-place upgrade kept pairing, preferences and widget |
| v0.60.0 r7 | 2026-09-22 | v0.60.0 | Pages widget Breakdown and Activity layout | Yes: installed over r6, widget kept |

Earlier APK checksums and detailed validation records remain in their tagged
release assets and the Git history of this page.
