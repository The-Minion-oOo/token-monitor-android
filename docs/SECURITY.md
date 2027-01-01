# Security and privacy

## Optional display features in the r2 release

Automatic currency conversion contacts the same public currency services as
desktop: jsDelivr's `@fawazahmed0/currency-api` feed, with the project's
`currency-api.pages.dev` feed as fallback. Requests contain no Hub address,
secret, account or usage data. HTTPS uses system certificate authorities;
redirects are rejected, reads are bounded, and requests stop when the app leaves
the foreground. Widgets use saved rates. USD and manual-rate display need no
currency request.

Currency requests send `Token-Monitor-Android/<version>` as their User-Agent,
instead of Android's device-model-containing default.

The diagnostic report is an allowlist of versions, route category and state
flags/counters. It excludes addresses, secrets, account identities, raw errors,
conversation text and cached responses. Preview precedes copy/share; neither
action is automatic. Sharing uses Android's chooser. The chosen recipient or
clipboard reader receives the previewed report.

Language resources are bundled. App language, display currency, visibility and
tool ordering do not change Hub settings or provider credentials. Payment notes
and account bindings remain local snapshot content and may be private; they are
not included in diagnostic reports or widget labels.

## Pairing QR privacy

Camera permission is optional and requested only from **Scan QR code**. The
in-app scanner uses the camera while open in the foreground. It decodes frames
on the phone, releases the camera before the address review and never saves or
uploads frames. The preview window uses Android's secure flag to keep the live
QR out of screenshots, screen recordings and the recent-apps preview.
**Choose QR image** remains available without camera permission.

Both inputs display the destination and keep the secret hidden. The app reaches
the Hub only after **Connect**. Public HTTPS QR review also requires an explicit
internet opt-in for that pairing. A pairing QR carries the shared Hub secret.
Keep it private and remove copies after pairing.

## Network boundary

The app accepts Tailscale addresses by default and recommends that route. Private
LAN addresses require an explicit setting. A separate **Allow an internet Hub over
HTTPS** setting starts off, including for existing pairings. It permits public DNS
names only over HTTPS. Saving, the route guard and the HTTP client each enforce
that choice and refuse public HTTP before opening a request, including for stale
or altered saved addresses. IP literals, single-label names and private-use names
are not internet Hub targets. The home Wi-Fi fallback remains private-only.

The internet option connects to an already available HTTPS Hub, such as the
official Cloudflare Worker or a Node Hub behind an HTTPS reverse proxy. It does
not deploy a Hub, open a port or change desktop settings. TLS uses Android's
system certificate store only, without user-installed CAs or Hub certificate
pinning. Certificate and hostname failures stop the TLS handshake before HTTP
credentials are sent. The app reports those failures without printing secrets.

The network security configuration allows cleartext for existing Tailscale and
LAN IP routes. Android's domain rules cannot scope that permission by IP subnet;
the app therefore enforces HTTPS for internet routes in code at all three
boundaries. No debug trust override broadens the system trust store.

The Hub secret can also change Hub data, although Android only reads it. Use a
long random secret. If a phone is lost, change the secret on the Hub and every
connected desktop, then pair the phone again.

[Tailscale](https://tailscale.com/docs/reference/connection-types) normally
attempts a direct device-to-device connection and can fall back to an
end-to-end encrypted relay when network conditions require it. The app does not
operate a cloud relay or require the desktop Hub to be exposed on the public
internet.

The desktop Hub serves plain HTTP. Over Tailscale the traffic is encrypted by
Tailscale's WireGuard tunnel. On the optional home-network (LAN) route it is not
encrypted, so other devices on the same Wi-Fi could observe the Hub secret and
usage data. Use the LAN route only on a network you trust, and prefer Tailscale.

Home-network approval is saved with the specific Hub and address in encrypted
storage. The app compares the active connection's IP network, gateway, DNS,
search domains and transport with the configuration you confirmed. This check
reduces accidental use of a private HTTP address away from home. An unrelated
network can have the same settings, and a network that deliberately copies
them can pass the check. HTTP still exposes the bearer and usage data on that
connection.
The app rechecks the match and binds the protected reads to the same Android
network used for the Hub health check. A physical network that needs confirmation
does not gain approval from another saved Hub.

Before any request, including the identity check, the app confirms the route
fits the phone's current networks. A Tailscale address or MagicDNS name is
tried only when a VPN's link addresses include `100.64.0.0/10` or
`fd7a:115c:a1e0::/48`. A different VPN cannot authorize that route or unlock a
home address on mobile data. Home routes require physical Wi-Fi/Ethernet or
the Tailscale VPN, including a subnet router. Missing network information fails
closed. `.ts.net` names must resolve to Tailscale addresses; `.local` names must
resolve only to private IPv4 or ULA, link-local or site-local IPv6 addresses.
Unresolved names, empty answers and mixed private/public answers are rejected.

HTTP Hub reads, streams and unauthenticated discovery probes explicitly bypass
the system proxy, keeping the bearer secret out of a configured HTTP proxy.
HTTPS Hubs retain normal proxy support and system-CA certificate verification.

The desktop Hub secret is sent as a bearer credential only to the validated Hub address. It is never logged or included in diagnostics.

Requests that carry the secret also carry a phone label in `x-token-monitor-phone`.
With it, a desktop can tell that Wi-Fi and Tailscale are the same phone. The label
is 32 random characters that the app makes once for each saved Hub, so two Hubs
can't compare them. It contains nothing from the phone, such as a serial number,
the model or an Android ID. It is stored encrypted with the saved Hub and deleted
with it. The public health check and the search for a Hub never send it.

The unauthenticated health response must identify a Token Monitor Hub before the
first protected request is sent. HTTP redirects are rejected so an authenticated
request cannot move the bearer secret to another host.

## Local storage

- The Hub URL and secret are encrypted with a non-exportable Android Keystore key.
- The app-private snapshot cache stores compressed Hub JSON responses, including usage and account/device/project metadata returned by the Hub. It is not separately encrypted by the app; Android app isolation protects access. Pairing credentials use the separate Keystore-backed store.
- Android backup/data-transfer rules exclude pairing and snapshot storage.
- Background-refresh preferences hold only consent, interval, Wi-Fi choice,
  success/failure timestamps, secret-rejection state and response-byte metadata.
  They contain no Hub address, secret or response content and are excluded from
  backup and transfer by the shared-preference exclusion.
- A secret typed into the connection form is held only in memory, not saved in
  Activity instance state. Home-address repair reads the existing encrypted
  pairing and does not expose its secret back to the form.

Desktop model aliases are saved in the same app-private preferences as the
pairing, excluded from backup and transfer. Their display labels may be private.
They share the pairing lifetime and are cleared with a changed Hub or secret.
Presentation folding derives view data from the saved usage responses.

## Read-only API use

Hub access uses these reads.

- `GET /api/health`
- `GET /api/stats`
- `GET /api/devices`
- `GET /api/history`
- `GET /api/subscriptions`
- `GET /api/stats/stream`
- `GET /api/fixed-ranges` for rolling ranges and `GET /api/all-time-projects` while Projects shows Total
- `GET /api/sync/settings/modelAliases` while the dashboard is visible

It does not call ingest, subscription mutation, or device deletion routes.

Two optional connection features operate only within private address ranges:

- The **home Wi-Fi fallback** is a second saved address that must pass the
  same private-network validation. The secret is sent only to whichever of the
  two saved addresses identifies itself as a Hub.
- **Find** searches the private `/24` network of the phone's current Wi-Fi or
  Ethernet connection (never mobile data or a VPN) for a Hub by reading the
  unauthenticated `/api/health` endpoint. It never sends the secret, and stops as
  soon as one Hub answers.

The same search also runs without a tap when a paired Hub may have moved. That
happens only while the dashboard is open, none of the saved addresses answer, and
the phone is on the network that was confirmed for the saved home address. It
runs about once a minute for the first five minutes and at most once every 10
minutes after that. It looks on the port the Hub used, then on the default port,
and says so when a Hub answers only on that other port. What happens with a Hub it finds depends on the Hub:

- **It proves that it knows the secret.** The app sends a random challenge with
  the public health request. The Hub answers with an HMAC-SHA256 of the challenge
  and of the address the phone reached it on, keyed with the secret. The secret
  isn't sent for this, an old answer can't be used again, and another computer
  can't pass off the real Hub's answer as its own. The app then switches to that
  address and says so.
- **It doesn't.** Older Hubs ignore the challenge. The app shows the address, and
  the secret goes there only after you tap **Use it**.

Either way the new address is saved only after the Hub accepted the secret, and
it replaces the old one. If anything fails, the saved pairing stays as it was.
The proof doesn't encrypt anything: home connections still use plain HTTP on your
own network, as described above.

The **Leaderboard** view reads the desktop's public community ranking. It
requests nothing until you tap **Show the leaderboard**, and hiding the view in
Settings takes that permission back. After that, and only while the view is
open, it reads:

- `https://leaderboard.javis-ai.com/v1/`: rankings, daily ranks, public profiles and name search
- `https://avatars.githubusercontent.com/`: profile pictures by GitHub account number

These requests carry no Hub address, secret or usage. The service receives your
search text and the GitHub account numbers of the people you follow and of the
profile you pick as yours. Like any website, both hosts see the phone's internet
address. The app keeps the follow list and your picked profile in app-private
storage, which stays out of backups, and pictures only in memory. Redirects are
refused. Joining the ranking makes usage public, so only the desktop does that.

**System status** reads the totals your computers share with the Hub: CPU,
memory, GPU, storage, network and disk. It asks only while the page or its Home section
shows, with the same secret as every other read. The readings stay in memory,
and the phone sends none of its own.

A **recap video** is made on the phone and kept in the app's cache. It leaves
only through Android's share sheet or into a file you pick, and one older
than a day is removed at the next export or share. Costs are left out unless you turn them on.

**Export usage** in Trends writes a CSV file to the app's cache and opens
Android's share sheet. The file has dates, tool or model names, tokens and cost,
with no device, account, project or session names. Files older than a day are
removed at the next export or report.

**Report a bug** and **Suggest a feature** in Settings open a GitHub form in the
browser. The address carries only the app version and the Android version. The
app sends nothing itself, and what you submit on GitHub is public.

The Status view reads public service-health feeds while it is visible, with
up to four requests in flight. The requests carry neither Hub credentials
nor Token Monitor usage data.
DeepSeek uses the official Atom incident feed, with a 1 MiB response cap and
bounded XML depth/entry count. DTD and entity declarations are rejected before
parsing; the reader cannot load external entities. DeepSeek requests refuse
redirects. An invalid feed reports Unknown rather than healthy.

Opening App updates checks this app's latest published GitHub release. A
download starts only after the user taps Download and install. These HTTPS
requests do not include the Hub secret or usage data. Before handing the APK to
Android, the app verifies the release checksum, package identity, version code,
and pinned release signing certificate. Android controls installation approval.

## Lifecycle and resource use

### Background widget refresh

The optional background refresh permits one
periodic JobScheduler job only after choosing 30 or 60 minutes. The default is
Off, with Wi-Fi only enabled. A placed widget, saved pairing and a secret that
has not been rejected are required; losing any requirement cancels the job.

Each run must finish within 45 seconds, skip an active dashboard or widget
Live/Refresh session, and use the existing validated read-only Hub routes. It
must not open an SSE stream, display a notification, acquire an app wake lock,
or add a dependency. Failure keeps the last successful snapshot and marks it
stale; secret rejection stops scheduling until pairing is successfully verified.
Wi-Fi only must prevent cellular requests, including when Tailscale is active.
The run decides from the physical network under the VPN, not from JobScheduler's
network type, so a VPN that reports itself as metered cannot block or permit it.

The persisted job requires `RECEIVE_BOOT_COMPLETED` solely because
Android requires that permission for JobScheduler to restore a persisted job
after reboot. Android restores the job; the app will register no boot receiver.
The job checks Off, placed widgets, secret rejection, active dashboard/widget
work and Wi-Fi eligibility before constructing a repository or decoding its
cache. It rechecks admission after any previous job completes, and rechecks
ownership, the deadline and Wi-Fi before each request. Deadline or network
failure marks the retained data stale. Once a new snapshot is applied, delayed
cache persistence cannot turn that successful refresh into a failure.
An overnight preview phone run used synthetic data and completed eight bounded
refreshes. The persisted job returned after reboot without opening the app and
completed a post-reboot read. Android's per-app power attribution is an estimate,
and a matching Off baseline was not measured.
No UI test helper or persistent instrumentation was used on the phone.

### Current foreground widget sessions

A user-started dataSync foreground service supports widget Live for one hour with
a 30-second refresh cadence, or a single refresh for up to 45 seconds. It shares
the dashboard repository, requests notification permission to expose Stop, and
stops without restarting after expiry, removal of the last widget, or a process
kill. These explicit sessions do not automatically restart. The separate opted-in
periodic job is described above. There is no app wake lock, boot receiver,
analytics SDK or advertising SDK.

`ACCESS_NETWORK_STATE` lets an active dashboard or widget session reconnect after a route changes.
On Android 17 and newer, `ACCESS_LOCAL_NETWORK` is requested for a chosen LAN
operation. Denial or revocation excludes home routes without erasing pairing;
Tailscale routes remain eligible. Discovery sends no secret. Saving a replacement
home address requires a successful authenticated check of that address.
The home-screen widget reads saved data while Live is off and receives current snapshots during an explicit session. It
shows saved totals, estimated cost, quota windows, and a small usage chart according
to its size. Adding it makes those figures visible on the launcher; account emails,
project labels, session identifiers, and connection credentials are omitted.

## Data visible on the phone

Hub responses can include device names, model/tool attribution, project folder labels, session identifiers and titles, account email/plan metadata, costs, and normalized limits. Conversation titles can reveal sensitive text and appear in Home and Sessions when the Hub provides them; they are not displayed on the home-screen widgets. Account emails are hidden by default and can be shown only through an explicit display setting. The Hub does not send absolute project paths or prompt/response transcript bodies.

When **Show session titles** is off, search also excludes title text. The cached
Hub response may still contain titles; hiding them does not delete stored data.

## Reporting a problem

Do not include a Hub secret, unredacted account email, raw Hub response, or private tailnet address in a public issue. Reproduce with the sanitized fixture Hub when possible.

## Model names and promoted Live notifications

The optional `GET /api/sync/settings/modelAliases` belongs only to the visible
dashboard. It uses the same authenticated HTTP client, route/consent guard,
redirect rejection and cancellation generation as other reads. A rejected secret
stops active work immediately. Missing support leaves raw names visible. Widget
Live, manual Refresh and periodic jobs use the saved settings. Display sums use
the Hub’s reported costs.

The visible dashboard can also read `GET /api/sync/settings/limitAccountPresentation`
when the Hub advertises a revision. The same authentication, route and redirect
checks apply. Android keeps the shared display names and order in memory for
the current pairing. Widget runs do not request this document.

`POST_PROMOTED_NOTIFICATIONS` is a normal manifest permission required by
[Android’s Live Updates API](https://developer.android.com/develop/ui/views/notifications/live-update).
It lets the system consider an eligible ongoing Live notification for promotion.
Android applies it as a normal permission. Notification permission, the system
promotion setting, an explicit start, the one-hour expiry and Stop govern Live. Session notification
content contains counts and quota/usage readings, without titles, identifiers,
account emails or pairing credentials.

The Samsung card on Android 17+ adds undocumented notification extras only while
the phone is awake and unlocked and notification settings allow it. They contain
the app's own package and icon, the existing status headline, app name and expiry,
plus native card options. The system uses the same Stop PendingIntent. The card
adds no permission, system-setting write, connection or background work. Earlier
versions, locked phones and disabled promotion use the ordinary notification.
Native fallback views are rendered before adding Samsung fields to retain the
correct app name. The session receiver observes screen-off, screen-on and unlock,
and is unregistered when the service ends. Reading screen/keyguard state needs
no new permission, wake lock or battery exemption.
