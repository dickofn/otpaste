# OTPaste

A tiny Android app that reads each incoming SMS on the phone, finds the one-time
code, and copies it to the clipboard before you have switched apps.

```
SMS arrives ─▶ code found ─▶ on your clipboard ─▶ paste
```

- **Private.** SMS text and codes never leave the phone. The only network request
  the app makes is an update check against this repository's public releases.
- **Small.** One screen, plain Kotlin, no background service.
- **Built for Indonesian SMS** as well as English and Chinese: bank messages full
  of amounts, card digits and hotline numbers still give the right code.

**Status: not built yet.** This repository currently holds the design and the
build plan:

| Document | What it is |
|---|---|
| [`docs/superpowers/specs/2026-12-03-otpaste-design.md`](docs/superpowers/specs/2026-12-03-otpaste-design.md) | What the app does and why |
| [`docs/superpowers/plans/2026-12-03-otpaste-v1.md`](docs/superpowers/plans/2026-12-03-otpaste-v1.md) | The task-by-task build plan |
| [`app/src/test/resources/sms-corpus.json`](app/src/test/resources/sms-corpus.json) | SMS test corpus the detector must pass |

Install steps and a download link land here with v1.0.0.

## License

MIT
