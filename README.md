# OTPaste

A tiny Android app that reads each incoming SMS on the phone, finds the one-time
code, and copies it to the clipboard before you have switched apps.

```
SMS arrives ─▶ code found ─▶ on your clipboard ─▶ paste
```

- **Private.** SMS text and codes never leave the phone, and OTPaste never writes
  them to disk. (If you turned on Android's own notification history, the system
  keeps the code notification there, as it does for every other notification.)
  The only network request the app makes is an update check against this
  repository's public releases.
- **Small.** One screen, plain Kotlin, no background service. The APK is under 5 MB.
- **Built for Indonesian SMS** as well as English and Chinese: bank messages full
  of amounts, card digits and hotline numbers still give the right code.

## Download

**[Latest release](https://github.com/dickofn/otpaste/releases/latest)**: download
`otpaste-<version>.apk` from the Assets list. Android 8.0 (API 26) or newer.

## Install

| Step | What to do |
|---|---|
| 1 | Open the downloaded APK from your Files app. Allow your browser or Files app to install apps if Android asks. |
| 2 | If **Play Protect** warns about the app, tap "More details", then "Install anyway". It warns because the app reads SMS and is not from the Play Store. The code is public in this repository. |
| 3 | Open OTPaste. Tap **Allow** next to the SMS permission, then next to notifications. |
| 4 | If **Allow** is greyed out or does nothing, see below. |

### "Allow restricted settings" (Android 15 and newer)

Android can block the SMS permission for an app that was installed from an APK
file (not from the Play Store). To lift it:

```
Settings ▶ Apps ▶ OTPaste ▶ ⋮ (top right) ▶ Allow restricted settings
```

OTPaste shows this help itself, with an **Open App info** button, when the SMS
permission gets refused. After that, go back to OTPaste and tap **Allow** again.

### Updating

Open OTPaste, tap **Check for update**. When a newer version exists, tap
**Download**, then **Install**. The first time, Android asks you to allow OTPaste
to install updates.

## Which messages work

Works:

- SMS from banks, e-commerce and apps (number or name as sender)
- Indonesian, English and Chinese text
- Codes of 4 to 8 digits, or 3+3 split by a space or dash, in a message that has
  a word like OTP, kode or code
- App closed, phone locked

Does not work:

- WhatsApp messages
- RCS chat messages in Google Messages
- Email
- Messages that arrived before you installed, or with no code word in them

WhatsApp, RCS and email are not SMS, and Android hides them from other apps. Only live SMS is read
(`RECEIVE_SMS`, never `READ_SMS`), so there is no history of past codes.

If a code arrives late on a Xiaomi, Oppo, Vivo or Samsung phone, turn off battery
optimisation for OTPaste in its App info.

Android 11 and newer can pause an app you have not opened for a few months, which
would stop OTPaste copying. While that is on, OTPaste's home screen says so, with
an **Open settings** button to turn it off.

## Permissions

| Permission | Why |
|---|---|
| `RECEIVE_SMS` | See a message as it arrives |
| `POST_NOTIFICATIONS` | Show the copied code (Android 13 and newer) |
| `INTERNET` | Update check against GitHub only |
| `REQUEST_INSTALL_PACKAGES` | Hand the downloaded update to Android's installer |

No `READ_SMS`, no accessibility service, no foreground service, no boot receiver.

## A message was read wrong

1. Open OTPaste and paste the message into **Try the detector** (**Coba deteksi**).
   It shows what code it finds.
2. [Open an issue](https://github.com/dickofn/otpaste/issues/new) with the message
   text. **Change the digits first** (the code, card numbers, amounts) and keep the
   wording. Never post a live code: this repository is public.

Each reported message becomes an entry in
[`app/src/test/resources/sms-corpus.json`](app/src/test/resources/sms-corpus.json)
before the fix, so it stays fixed.

## Bahasa Indonesia

Download APK terbaru dari [halaman Releases](https://github.com/dickofn/otpaste/releases/latest).

1. Buka file APK dari aplikasi Files, lalu install. Kalau Play Protect kasih
   peringatan, tap "Detail lainnya" lalu "Tetap instal". Kodenya open source, ada di repo ini.
2. Buka OTPaste, tap **Izinkan** untuk izin baca SMS masuk, lalu untuk notifikasi.
3. Tombol Izinkan abu-abu? Buka **Info aplikasi**, tap titik tiga di kanan atas,
   lalu **Izinkan setelan terbatas**. Balik ke OTPaste dan tap **Izinkan** lagi.
4. Kode OTP dari SMS otomatis ter-copy. Tinggal paste.
5. Update: buka OTPaste, tap **Cek update**, lalu Download dan Install.

SMS salah baca? Paste di **Coba deteksi**, lalu buat issue dengan angkanya sudah
diganti.

## Build from source

JDK 17 and the Android SDK (platform 36) are needed.

```bash
./gradlew testDebugUnitTest      # detector, semver, release parsing
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug
./gradlew assembleRelease -PversionName=1.2.3   # unsigned unless signing values are set
```

A signed release comes from the tag-driven workflow in
[`.github/workflows/release.yml`](.github/workflows/release.yml). Design notes are
in [`docs/superpowers/specs/2026-12-03-otpaste-design.md`](docs/superpowers/specs/2026-12-03-otpaste-design.md).

## License

MIT
