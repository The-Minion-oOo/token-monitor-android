# Contributing

Thanks for looking at this. The app is small on purpose, and the rules below
keep it that way.

## Before you start

- Read [`docs/DEVELOPMENT.md`](docs/DEVELOPMENT.md) for the toolchain,
  commands, and conventions, and [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
  for how the pieces fit.
- The app is a read-only dashboard for the desktop Token Monitor Hub. Changes
  that add collection, remote control or telemetry are outside scope. The
  existing widget foreground service is opt-in and bounded; changes to its
  lifecycle or permissions require explicit review. Changes that widen the network boundary need
  a clear reason in the pull request.
- The desktop widget is the design reference. If you are changing how
  something looks or reads, compare it with the desktop first and say so in
  the pull request.

## Workflow

1. Branch from `main` with a short task-based name (`text-size`,
   `settings-sections`).
2. Make the change with tests where a pure function is involved.
3. Run the same checks CI runs:

   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
   node tools/check-docs.mjs
   node tools/check-release.mjs
   node --test tools/tests/*.test.mjs
   ```

   CI also runs the emulator interaction suite; see
   [`docs/DEVELOPMENT.md`](docs/DEVELOPMENT.md) to run it yourself.

4. Exercise the change on an emulator or phone. For visual changes, capture a
   screenshot from the fixture Hub, never from a real Hub.
5. Open a pull request against `main`. In **Summary**, describe the change and
   why it matters, and link the related issue. In **Validation**, use the
   checklist to track the checks that apply. Mark a check after it passes and
   record the result and where it ran. Attach the test-data screenshot for UI
   work. CI must be green before merge.
6. Merge with a merge commit, so every commit stays in `main`. Keep each commit
   one clear step with a subject that explains it. The pull request title becomes
   the subject of the merge.

Use the [Android release issue template](.github/ISSUE_TEMPLATE/release.md) to
track release checks that span the code PR, publishing and the docs PR.

## Commit messages and pull requests

Write them plainly: a short imperative subject such as
`Add an optional home Wi-Fi fallback address`, and a body only when the diff
does not explain the why. No ticket jargon or severity labels.

## Never commit

- Hub secrets, Tailscale addresses, account emails, device names, or raw Hub
  responses. Use the sanitized fixtures under `app/src/test/resources`.
- Keystores, signing passwords, or scripts that contain them.
- Screenshots taken from a real Hub. The README gallery uses the showcase
  fixture only.
- Build output, IDE files, or `local.properties`.

## Reporting problems

Open an issue with the app version (Settings → App updates), the desktop
Token Monitor version, the shortest steps that show the problem, what you
expected, and what happened. Reproduce with the fixture Hub when you can.
Do not paste a Hub secret, an unredacted account email, or a private network
address into an issue.
