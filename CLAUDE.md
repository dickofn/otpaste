# OTPaste

Android app, plain Kotlin + Jetpack Compose, single module `app`. Package
`io.github.dickofn.otpaste`. Public repo `dickofn/otpaste`.

**Status:** v1.0.2 released 2026-12-03 (detector fixes #10 to #12; v0.9.0 kept as a pre-release). The v1 plan is
done; fixes go out as 1.0.x by tagging. Open: the owner's phone check (spike repeat,
restricted settings from a Files-app install, a real bank OTP) and Android developer
verification for Indonesia.

Read before any work:

- Spec: `docs/superpowers/specs/2026-12-03-otpaste-design.md`
- Plan: `docs/superpowers/plans/2026-12-03-otpaste-v1.md`

"exec otpaste" (or "exec otp copier") means: execute that plan from the first
unchecked task, with superpowers:subagent-driven-development.

## Rules that hold in every task

- No SMS body, sender or code is ever written to disk, logged, or sent over the
  network. `Log` calls never include message text or a code.
- The only host the app talks to is `api.github.com` and the release asset URL
  it returns. No analytics, no crash reporting, no other dependency that phones
  home.
- `OtpExtractor` stays pure Kotlin with no `android.*` imports, so its tests run
  on the plain JVM.
- Every SMS the detector gets wrong becomes an entry in
  `app/src/test/resources/sms-corpus.json` before the fix. Entries in that file
  are scrubbed: real wording, changed digits. Never paste a live code or a real
  card number into it; this repo is public.
- User-facing strings exist in all three of `values/`, `values-in/`,
  `values-zh/`. Indonesian uses the spec's copy table, not a formal translation.
  The Indonesian locale tag is `id`; its resource folder is `values-in/`.
- Regex in `OtpExtractor` uses `[0-9]` and `[A-Za-z]`, never `\d`, `\w` or `\b`:
  Android's regex engine treats those as Unicode-aware and the JVM tests do not.
- Commits: identity `Dicko <dickofn@gmail.com>`, no AI attribution lines.
- Installs on a real phone are the owner's job. Verify on the `pixel7` emulator
  (`orca emulator attach pixel7`, send SMS with
  `adb -s <serial> emu sms send <digits> "<text>"`, numeric sender only), shut it down
  when done. The emulator is API 35.

## Commands

```bash
./gradlew testDebugUnitTest      # detector, semver, release parsing
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug
./gradlew assembleRelease -PversionName=X.Y.Z   # local release build, unsigned unless
                                                # KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS,
                                                # KEY_PASSWORD are all set (a partial set fails)
git tag vX.Y.Z && git push origin vX.Y.Z        # release.yml builds, signs, publishes the APK
```
