# Keeping pace with desktop Token Monitor

## Version rule

Android v0.118.0 r1 targets desktop tag `v0.118.0`, peeled commit
`4f931b9b37fb373cf59f2503b3fd024201ade713`, in Gradle and `upstream.json`.
I checked that both released Hubs carry a computer's storage, the three Vercel
readings, two Antigravity logins and an OpenCode subagent's parent.
I checked that both released Hubs return the readings a computer shares, only
with the secret, and that the reworked live stream still delivers every update.
I checked that both released Hubs keep the link between a T3 Code session and
the work it delegated to another device.
I checked WorkBuddy credit packages and trimmed uploads against both released
Hubs.
I checked live updates from the released Hub and verified the Muse Web quota
and expired sign-in responses from both Hub runtimes.
I checked Raven and Augment Code usage and Antigravity's CLI quota and plan
against the released Node and Worker Hubs.
I checked the released Node and Worker for the Antigravity reset time and the
separate Muse Web and Code readings. Android uses its existing HTTPS route for
a desktop Hub that advertises an HTTPS reverse proxy.
I checked Gemini app accounts, Hermes Agent allowances and credits, and
device-local usage rollover on the released Node Hub and Worker.
I checked version 2 subscription reads, incremental usage and retained stale
quotas against both released Hubs.
I checked Codex top-up balances and the Antigravity weekly block on both
released Hubs.
I checked headless daily session and project sync against both released Hubs
and verified that Android keeps the summary rows and Antigravity plan name.
I checked Volcengine personal plans and Alibaba Team credit-cycle resets on
both released Hubs.
I checked the updated MiniMax International feed and the existing Hub reads
against the released desktop source.
I checked shared Antigravity CLI plans, Devin usage, Gemini 4 model names and
Mistral Vibe totals on both released Hubs.
I checked Antigravity CLI readings, retained unavailable quota and consolidation of
empty sign-in rows on both released Hubs.
I checked the released Goose scanner's call dates and verified daily attribution
and shared-title cleanup on the released Node and Worker Hubs.
I checked Antigravity context, Amp usage, and the reported Codex Work model on both released Hubs. The earlier Antigravity activity and compact-upload checks still run.
I checked the ordinary Node and Worker stats responses when a desktop publishes
an optional fixed-range revision.
I checked the reported Hub deployment and separate Notion credit pools.
I checked Junie and OpenCodeReview attribution, session context, and Qoder
and GLM Team quota rows on the released Node and Worker Hubs.
I checked quota separation, shared names and ordering, and product labels on the
released Node and Worker Hubs.
I checked that the Projects totals and sessions from a repository and linked worktree agree on the released Node and Worker Hubs.
I checked international and CN Qoder usage, quota identity across sign-ins,
and stream replacement against the released Hubs.
I checked Copilot account retention, DeepSeek tool fees, and live stream
recovery with the released Node and Worker Hubs.
I verified the expanded subscription currency list and larger desktop uploads
against the released Node and Worker Hubs. The app’s dashboard labels Cursor’s
included allowance using its reported period.
I checked Hark quotas, separate Qoder allowances and complete lifetime
active-day counts with the released Node and Worker Hubs.
I checked last-used session models and Gemini CLI totals with the released
Node and Worker Hubs, alongside earlier Mistral and MiniMax readings.
The merged model-name and Live-status work is also included. Its remaining
phone checks are tracked in [#146](https://github.com/The-Minion-oOo/token-monitor-android/issues/146).
Earlier Kiro/Copilot and Manus/Muse checks and startup safeguards are retained.
I checked Claude plan labels, weekly-only quotas and Trae credit summaries against
the released Node and Worker Hubs. Proxy settings and browser credentials stay
on desktop. The v0.83.0 r2 revision adds the initial Home fallback timeout. I closed
[#115](https://github.com/The-Minion-oOo/token-monitor-android/issues/115) after
normal phone use no longer showed the startup lag.
Earlier checks cover archive reconciliation, observed model components and the removal of
Codex cache-expiry estimates against the released source. Android reads the
reported breakdown maps and keeps unknown evidence unclassified.
Earlier checks cover v4 stream revisions, session reasoning effort, personal Volcengine
quotas and Codex plan labels against the released Node and Worker Hubs. Every
wire revision is applied before coalescing presentation. Older Hubs keep their
complete-snapshot fallback. Desktop plugins stay on desktop. Earlier Muse,
Ollama and Claude support is retained.

The twelve languages, payment/provider details and display controls from
v0.79.0 r2 are retained. Android still uses the five-second complete-update limit.
Published release identity stays separate from candidate metadata in `release.json`.
The v0.81.0 r2 release introduced Android-only route, stream and
background-refresh hardening from #106. Those protections are retained.

The latest published release is
[`android-v0.118.0-r1`](https://github.com/The-Minion-oOo/token-monitor-android/releases/tag/android-v0.118.0-r1),
recorded with its source commit in `release.json`.
It retains opt-in HTTPS, optional background widget refresh and the
r5 physical-network check underneath Tailscale. Earlier phone evidence applies
only to the builds named in [Validation](VALIDATION.md).

An Android-only fix increments `versionCode` and the GitHub release revision,
for example `android-vX.Y.Z-rN`, without changing the visible compatibility
version. A newly verified desktop release updates the visible version to match
it and starts again at release revision 1.

## Update procedure

1. Run `tools/check-upstream.ps1` or the scheduled GitHub workflow.
2. Read the upstream release notes and diff these areas first:
   - `docs/API.md`
   - `src/hub/server.js`
   - `src/shared/history.js`
   - `src/shared/usage.js`
   - `src/electron/renderer` view and presentation helpers
3. Save sanitized responses for every Android read endpoint under a new `app/src/test/resources/protocol/vX.Y.Z` directory.
4. Sort each change into one of four contained lanes:
   - stable wire fields in `HubDtos` and `HubProtocolParser`;
   - stream event delivery and freshness merging in `HubStreamProtocol`;
   - reusable display semantics in focused presentation helpers such as
     `SessionPresentation` and `VendorPresentation`;
   - native Android layout changes only when the new data improves a mobile view.
5. Keep prior fixture tests when backward compatibility is expected. An omitted
   optional field must retain its previous behavior.
6. Compare Android screens with the new upstream screenshots and renderer tokens.
   Desktop-only window features do not become Android work by default.
7. Update `upstream.json`, Gradle compatibility fields, README compatibility table,
   candidate release notes, and validation evidence together.
8. Run unit tests, lint, debug/release builds and emulator interaction checks.
   Use the phone gate for significant networking, lifecycle or widget changes;
   otherwise say in the release notes that I haven't phone-tested the build.

The scheduled check reports a release and closes obsolete automated review
reminders already covered by the verified baseline. It preserves manual issues
and closed review decisions, and never merges upstream code automatically.
The pinned-source contract workflow also exercises the released Hub with
synthetic data and passes its responses through Android's parser; see
[Development](DEVELOPMENT.md). Desktop renderer code cannot be copied wholesale
into a native Android app, and protocol or privacy changes require review.

## Why updates stay contained

The wire adapter, stream reducer, domain model, and presentation rules are separate.
Additive fields are ignored safely. New useful fields are mapped once in the parser,
incremental transport events are merged without teaching screens about SSE, and UI
semantics are tested without Compose. Most upstream releases should therefore require
a versioned fixture plus small adapter changes rather than a dashboard rewrite.
