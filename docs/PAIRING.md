# Pair with your desktop

The phone reads your usage from the Hub inside desktop Token Monitor. Pairing
takes about a minute: turn the Hub on, then give the phone its address and secret.

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="images/icons/wifi.png" width="32" height="32" alt=""><br><b><a href="#home-wi-fi">Home Wi-Fi</a></b><br>The simplest. Phone and desktop on the same home network. Nothing else to install.</td>
    <td align="center" valign="top" width="33%"><img src="images/icons/tailnet.png" width="32" height="32" alt=""><br><b><a href="#tailscale">Tailscale</a></b><br>At home and away, through your own private network.</td>
    <td align="center" valign="top" width="33%"><img src="images/icons/internet.png" width="32" height="32" alt=""><br><b><a href="#internet-https">Internet (HTTPS)</a></b><br>For a Hub you already run online. Off by default.</td>
  </tr>
</table>

<p align="center">You can use Home Wi-Fi and Tailscale together. The phone tries whichever address
answered last and switches on its own when you leave home or come back.</p>

## Turn on the Hub

<img src="images/icons/desktop.png" width="24" height="24" alt=""> On the desktop:

1. Open Token Monitor **Settings → Multi-device Sync**.
2. Choose **Host Hub**. Keep Token Monitor running; quitting it stops the Hub.
3. Note the addresses in the list and copy the **Hub secret**.

Treat the Hub secret like a password. Don't post it in screenshots or support
requests.

Using several computers? Host the Hub on one of them, and set each of the others to
**Connect to a hub** with that Hub's address and secret. The phone connects once
and shows every computer.

## Home Wi-Fi

<img src="images/icons/phone.png" width="24" height="24" alt=""> With the phone on the same Wi-Fi as the desktop:

1. In the app's **Settings → Connection**, turn on **Use Wi-Fi as the main Hub address**.
2. Tap **Find**. The app looks for the Hub on your home network and fills in its
   address. You can also type the address from the desktop's list, such as
   `192.168.1.20`.
3. Paste the **Hub secret** and tap **Connect**.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="images/pair-steps-dark.webp">
    <img src="images/pair-steps-light.webp" alt="The first-run screen with fields for the Hub address and secret, and Settings → Connection with a made-up home address and the Find button." width="600">
  </picture>
</p>

<details>
<summary><b>Android 17 asks for local-network access</b></summary>

When prompted, choose **Confirm home network** on your home Wi-Fi. Approval is
specific to the Hub and its saved address. For a Hub saved before this change,
open **Settings → Connection** once while at home and choose **Confirm home
network**. Android can use the saved approval after you restart and unlock your
phone.

Android 17 asks for permission the first time you choose Home Wi-Fi or tap **Find**.
If you say no, the saved pairing stays and a Tailscale route still works. Tap
**Allow home Wi-Fi access** to ask again, or use the link to Android's app
settings if no prompt appears. Turning the permission off later pauses home
routes until you allow it again.

</details>

### If the desktop's address changes

Home routers sometimes give the desktop a new address, and the phone then can't
find it. Open the app at home. When none of the saved addresses answer, it looks
for the Hub on your home Wi-Fi by itself:

- If the Hub can prove that it knows your secret, the app switches to the new
  address and tells you. This needs a Hub that supports it.
- With any other Hub, the app shows the address it found and asks. Tap **Use it**
  if it's yours, or **Not now** to leave everything as it is.

You can also do it yourself, at home:

1. Open **Settings → Connection** and tap **Find**, or type the new address.
2. Tap **Test and save home address**.

The app tries the new address with the secret it already has. If it works, it
saves it and keeps everything else as it was. If it doesn't, nothing changes.

<details>
<summary><b>How Find works</b></summary>

**Find** runs when you tap it. The app also searches by itself, but only while it
is open, none of the saved addresses answer, and the phone is on the home network
you confirmed for that Hub. It then searches about once a minute for the first
five minutes and at most once every 10 minutes after that, never on mobile data
or another Wi-Fi.

If you run two Hubs on one computer, the app may find the other one first. It
then says that this Hub uses a different port than yours. Choose **Not now**; the
app keeps looking for your own.

A search stays within private home-network addresses and asks each one only for
the Hub's public identity. Your secret isn't sent until you connect, test an
address, tap **Use it**, or the Hub proves that it already knows the secret.

The home address must be private: it starts with `10.`, `172.16` to `172.31`
or `192.168.`, or ends in `.local`. Public addresses are refused.

</details>

<a id="recommended-tailscale"></a>

## Tailscale

1. Install [Tailscale](https://tailscale.com/) on the desktop and the phone, and
   sign both into the same tailnet. Each person uses their own Tailscale account.
2. On the desktop, copy the Tailscale address from the Hub's list. It starts
   with `100.`.
3. In the app, enter it as the **Hub address**, paste the **Hub secret** and tap
   **Connect**. You can type just the numbers; the app adds the rest.

### Use Tailscale and Home Wi-Fi together

Add your home address as **Home Wi-Fi address (optional)** too. Then you don't
have to change anything:

- At home with Tailscale off, the phone uses Home Wi-Fi.
- Away on mobile data, it uses Tailscale.
- The header shows which one answered: **Tailscale**, **Home Wi-Fi** or
  **Private network**. **Settings → Hub status** shows the same.

Tailscale can stay on at home. When both devices are on the same network, it
usually takes the direct local path.

<a id="optional-internet-hub-over-https"></a>

## Internet (HTTPS)

For a Hub that already runs online, such as the desktop project's Cloudflare
Worker Hub, or a Node Hub behind an HTTPS proxy with a valid certificate. The
[Cloudflare Hub guide](CLOUDFLARE_HUB.md) covers the Worker setup.

On desktop v0.111.0 and later, a Hub that already has an HTTPS reverse proxy can
list its HTTPS address for pairing. On the desktop, open **Host hub on this device
→ HTTPS reverse proxy**. Use the HTTPS address shown there in the steps below.
See the [desktop Hub configuration guide](https://github.com/Javis603/token-monitor/blob/v0.111.0/docs/configuration.md) for proxy setup.

1. In the app's **Settings → Connection**, turn on **Allow an internet Hub over HTTPS**.
2. Enter the Hub's public name, such as `hub.example.com`, as the **Hub address**.
   The app uses HTTPS and port 443 unless you give another port.
3. Paste the **Hub secret** and tap **Connect**.

<details>
<summary><b>Security details</b></summary>

- The switch only lets the phone connect. It doesn't expose a computer, open a
  port or deploy anything. With a Cloudflare Worker, desktops upload through
  outbound connections and need no open port. A Node Hub behind a public proxy is
  reachable from the internet on purpose. Never publish plain HTTP.
- Only public DNS names are accepted. IP addresses, single-word names,
  `localhost`, private suffixes, and addresses with a user name, path, query or
  fragment are refused.
- Android must trust the server's certificate through its system store.
  User-installed certificates aren't accepted, and the app doesn't pin one. Fix
  certificate and hostname errors on the Hub instead. Redirects are refused.
- The Hub secret can also change data on the Hub. Use a long random secret. If the
  phone is lost, change the secret on the Hub and on every desktop.
- Turning the switch off asks first when your main address is an internet Hub.
  To turn it back on, connect again with the Hub secret.

[Privacy and security](SECURITY.md)

</details>

## Saved Hubs

Keep more than one Hub on the phone. Open **Settings → Saved Hubs → Add Hub**,
enter its address and secret, and connect. A name is optional.

- **Switch** opens the chosen Hub on the dashboard. The widget follows it, and
  Widget Live stops.
- Each Hub keeps its own saved usage and background refresh settings.
- **Edit** renames or removes a Hub. Removing the active Hub takes you back to
  setup.

If Android can't read Saved Hubs, tap **Try again** first. If the message
persists, tap **Reset saved Hubs** and confirm. This removes your saved pairings
and cached readings from the phone while keeping your display preferences.
Use the address and secret from the desktop to pair again.

## Pairing with a QR code

This needs Android v0.118.0 or newer and a computer that shows a code. Token
Monitor for Rust has **Pair phone** since Desktop Preview 7, and I proposed the same for the
desktop app in [Javis603/token-monitor#1596](https://github.com/Javis603/token-monitor/pull/1596).
Without it, enter the address and secret as described above.

When desktop Token Monitor shows **Pair phone**, choose the Hub address your
phone can reach. Use **Scan QR code** during Android setup or in **Saved Hubs →
Add Hub** and point the camera at that code. The app requests camera permission
only when you choose to scan and closes the scanner when it reads a pairing
code. You can also transfer a saved image and use **Choose QR image**. The image
picker works without camera permission, and manual pairing is available on the
same screen.

Review the displayed address. For a public HTTPS Hub, turn on **Allow an
internet Hub over HTTPS** in the review. The switch starts off each time. Only
**Connect** contacts the Hub, and cancelling keeps the previous pairing and
internet access setting. A confirmed QR for an existing Hub address reuses
that profile after verification.

A code can hold two addresses, the Tailscale one and the home Wi-Fi one. The
review then shows both, and the app switches between them as it does when you
type them. If Tailscale doesn't answer while you pair at home, the app uses the
home address after you confirm the home network. Without that confirmation it
pairs over Tailscale only. If the phone already has this Hub under one of the
addresses, the scan adds the other one to the same entry. A code with one address
works as before. For now no released desktop makes a code with two. I agreed the
format with Token Monitor for Rust, which is getting it.

Treat the QR like the Hub secret. Transfer it privately and delete copies after
pairing. Android decodes camera frames and selected images on the phone.

## Troubleshooting

| What you see | What to check |
| --- | --- |
| **Connection refused** | Desktop Token Monitor is running, **Host Hub** is on, and no firewall blocks it. |
| **Unauthorized** | The secret changed. Copy the current **Hub secret** from the desktop and connect again. |
| Home Wi-Fi stopped working | The desktop's address changed. Open the app at home and it looks for the new one, or tap **Find**, then **Test and save home address**. |
| **Find** finds nothing | The phone is on the same Wi-Fi as the desktop, and Android 17's local-network access is allowed. |
| Works at home but not away | Both devices show online in Tailscale, and the **Hub address** is the `100.` address. |
| The "Tailscale" address starts with `169.254` | That's a Windows placeholder. Use the `100.` address shown in the Tailscale app. |
| The numbers look old | Check the time shown in Settings. The app keeps the last numbers when the Hub can't be reached. |
