# OTPaste: Design

**Date:** 2026-12-03
**Status:** Approved by the owner on the plan page; ready to build
**Plan:** `docs/superpowers/plans/2026-12-03-otpaste-v1.md`

OTPaste is an Android app that reads each incoming SMS on the phone, finds the
one-time code, and copies it to the clipboard. Nothing about the message leaves
the phone. It exists because the Copy button in Android's Messages app appears
only when Google's detector recognises the message, and for Indonesian bank SMS
it often does not.

```
Today                               With OTPaste
┌──────────────────────────────┐    ┌──────────────────────────────┐
│ Messages · DANAMON           │    │ OTPaste · dari DANAMON       │
│ WASPADA PENIPUAN,JGN BERIKAN │    │                              │
│ KPD SIAPAPUN!Kode OTP:915... │    │ 915274                       │
│                              │    │ Sudah di-copy. Tinggal paste.│
│ (Copy button: sometimes)     │    │ [Copy lagi]                  │
└──────────────────────────────┘    └──────────────────────────────┘
open message, read, switch, type    paste
```

## 1. Goals

| Goal | Measured by |
|---|---|
| The code is on the clipboard before the user is back in the asking app | Emulator: SMS sent, paste works with OTPaste closed |
| Indonesian, English and Chinese SMS all work | Every entry in `app/src/test/resources/sms-corpus.json` passes |
| SMS text and codes never leave the phone or reach disk | Code review of Task 4; the only network code is in `update/` |
| Updating is one tap inside the app | Emulator: older build sees a newer GitHub release and installs it |
| Small | Release APK under 5 MB |

Scope limits, each with its reason:

| Not in v1 | Why |
|---|---|
| Codes sent over WhatsApp, RCS chat or email | They are not SMS, and Android 15 hides OTP notifications from other apps |
| A history of past codes | A stored OTP list is a liability and nobody rereads it |
| Reading the SMS inbox | Live messages only, so `RECEIVE_SMS` without `READ_SMS` |
| Auto-filling the code into other apps | Needs an accessibility service, which is a far bigger trust ask |
| iOS | No API for third-party SMS reading |

## 2. Approaches

| | A. Plain Kotlin + Compose (chosen) | B. Expo, like Sisaldo | C. No INTERNET permission |
|---|---|---|---|
| SMS intake | Sisaldo's manifest receiver, standalone | Same receiver inside an Expo module | Same as A |
| APK size | 2 to 4 MB | about 57 MB | Same as A |
| Updater | In-app, GitHub Releases | In-app, GitHub Releases | "Check update" opens the browser |
| Trade-off | New Gradle project to set up | Familiar, but a JS runtime for one screen | Strongest privacy claim, one more tap per update |

A was chosen: Sisaldo's SMS code is already Kotlin
(`Sisaldo/modules/notify/android/src/main/java/expo/modules/sisaldonotify/SmsReceiver.kt`),
so the technique carries over with no Expo around it. C was offered and the
owner kept the in-app updater; "offline" therefore means the SMS path never
touches the network, and the single request the app makes is the update check.

## 3. Identity

| | Value |
|---|---|
| App name | OTPaste |
| Repo | `github.com/dickofn/otpaste`, public, MIT |
| Package | `io.github.dickofn.otpaste` |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |
| Version | `versionName` is the git tag without `v` (`1.0.0`); `versionCode` = major*10000 + minor*100 + patch |
| Release asset | `otpaste-<versionName>.apk` |

## 4. How a code gets to the clipboard

```
SMS arrives
   │  Android broadcasts SMS_RECEIVED. Only the system may send it:
   │  the receiver is declared with android:permission=BROADCAST_SMS.
   ▼
SmsReceiver            manifest-declared, fires with the app closed,
   │                   no service, no resident process
   │  Telephony.Sms.Intents.getMessagesFromIntent(intent)
   │  bodies joined in order; sender = first part's displayOriginatingAddress
   ▼
OtpExtractor.extract(body)        pure Kotlin
   │
   ├─ null ─────────▶ return. Nothing stored, nothing shown, nothing logged.
   │
   └─ code
        ├─▶ ClipboardWriter.copy(code)   ClipDescription.EXTRA_IS_SENSITIVE = true
        ├─▶ CodeNotifier.show(code, sender)
        │        title: the code   text: "Sudah di-copy. Tinggal paste."
        │        action: "Copy lagi"   setTimeoutAfter(notificationMinutes * 60_000L)
        │        tap: opens OTPaste; the notification stays until its timeout
        └─▶ ClipboardCleaner.schedule()  only if the setting is on
```

### 4.1 Permissions

| Permission | Why | Asked when |
|---|---|---|
| `RECEIVE_SMS` | See a message as it arrives | Setup step 1 |
| `POST_NOTIFICATIONS` | Show the copied code (runtime from API 33) | Setup step 2 |
| `INTERNET` | Update check against GitHub only | Install time |
| `REQUEST_INSTALL_PACKAGES` | Hand the downloaded APK to Android's installer | First update |

No `READ_SMS`, no foreground service, no boot receiver, no notification listener.

### 4.2 The unproven part: clipboard from the background

Android restricts clipboard **reads** to the focused app. A **write** from a
broadcast receiver is expected to work, but that is not proven on current
Android, so the first build task is a throwaway spike that settles three
questions on the `pixel7` emulator (API 35, the only system image installed)
and then on the owner's phone:

| Question | If yes | If no |
|---|---|---|
| Does `setPrimaryClip` work from `SmsReceiver` with the app closed? | Copy immediately (the design above) | Notification says "Tap to copy"; tapping opens `CopyActivity`, a transparent activity that copies once it has focus, then finishes |
| Does the "Copy lagi" broadcast action manage to write? | Action is a broadcast to `CopyAgainReceiver` | Action opens `CopyActivity` instead |
| Can the app tell from the background that the clipboard still holds its own clip (`getPrimaryClipDescription()?.label == "OTPaste"`)? | Cleanup clears only its own clip; default on, 3 minutes | Cleanup would wipe whatever was copied later, so it defaults to off and its label says so |

The spike's findings are written to `docs/spike-clipboard.md` and the plan's
later tasks follow whichever branch it proves.

### 4.3 Sideloading and the SMS permission

Android 15 and later can refuse the SMS permission to an app installed from an
APK until "Allow restricted settings" is turned on in App info. The setup screen
shows the three taps to lift it, with a button that opens App info, after any
SMS permission request that comes back denied while
`shouldShowRequestPermissionRationale` is false. That also covers an ordinary
"don't ask again" denial, where App info is the right place to go as well. It is
not shown before the first request. Dismissing the very first dialog by tapping
outside it also comes back denied without a rationale on Android 11+, so the help
shows then too; that is intended. The silent-denial flag, and the same flag for
the notification permission, are kept in the app's preferences (booleans only),
so after process death the help still shows and the notification step's Allow
opens the notification settings on the first tap. Each flag is cleared once its
permission is granted. `adb install` and `pm grant` bypass this
restriction, so it can only be checked by installing the APK from the Files app,
which is part of the owner's phone check.

## 5. The detector

`OtpExtractor.extract(body: String): String?` returns the code, digits only, or
null. One message gives at most one code.

| # | Rule | Example | Result |
|---|---|---|---|
| 1 | The message must contain a code word | `Transfer berhasil. Saldo Rp8.120.450` | null |
| 2 | Candidates: 4 to 8 digits, or 3+3 digits split by one space or dash. Letters may touch the digits | `ktzb-641207`, `OTP695173`, `731 204` | `641207`, `695173`, `731204` |
| 3 | Not a candidate: digits that are part of a decimal or grouped number, a time, or a longer number. A 4- or 5-digit run is also skipped when a digit and one space come before it, or one space and 3 or more digits follow it (phone groups are 3 to 4 digits; any `SPACE` member counts, NBSP included); a 6-to-8-digit run is never skipped for this. A 3+3 pair is skipped when 3 digits and a space come before it or a space and 3 digits follow it (`021 500 888`); this also loses a 3+3 code one space before a 3-digit number (`731 204 100 detik`) | `52.310,00`, `7:26PM`, `1234567890`, `0812 3456 7890`, `123 4567` skipped; `10:42 482913` | `482913` |
| 4 | Money is never a code | `Rp 75000`, `IDR 52.310,00` | skipped |
| 5 | Phone, card, account and reference numbers are never a code, including the tail of a dashed number. The field name may carry a colon, with a period or spaces before it; a period alone counts only after `ref`, `rek`, `no`, `tel`, `telp` and `hub`, so `via WA. 482913` still gives `482913`. A number right after an area code in parentheses is a phone number, and so is a 4-digit area code itself when `)` and a 3-digit group follow it (`(0361) 223 344`, while `(4829) berlaku` stays a code). A number in a link path after a domain is never a code (`s.id/2041`) | `Hub 1500090`, `No Kartu 4410`, `ref 20931`, `No. Rek: 12345678`, `Hub : 1500090`, `Ref. 20931`, `(021) 500 888`, `0812-3456-7890` | skipped |
| 6 | A year inside a date is never a code. A bare `-` or `/` marks a date only after a digit or a month name | `02-Dec-2026`, `02/12/2026` skipped; `AB-2041`, `AB/2041` | `2041` |
| 7 | Several left: nearest code word wins; 6 digits gets a small bonus | `Kode OTP 482913 ... ref 20931` | `482913` |

Exact patterns (Kotlin `Regex`, `IGNORE_CASE` on the word lists). They were
validated against the whole corpus by a JS reference run on 2026-12-03, and the
corpus test runs them on every build (changed in 1.0.1 for the colon after a field
name, space-grouped numbers, and the dash before a year; changed after 1.0.1 for
issues #10 to #12: area codes in parentheses, any `SPACE` in a grouped number, a
spaced colon after a field name, a bare period after an abbreviated one, the slash before
a code, the area code itself, 3+3 groups inside a longer number, and link paths). The
changes after 1.0.1 were checked by the Kotlin corpus test only, not by a new JS
reference run:

```
CODE_WORD = otp|kode|code|verifi|(?<![A-Za-z])pin(?![A-Za-z])|token|passcode|
            password|sandi|otentikasi|autentikasi|验证码|校验码|动态码|动态密码|确认码
CANDIDATE = (?<![0-9.,]|[0-9][:/-])
            ((?<![0-9]{3}SPACE)[0-9]{3}[ -][0-9]{3}(?!SPACE[0-9]{3})|
             [0-9]{6,8}|
             (?<![0-9]SPACE)[0-9]{4,5}(?!SPACE[0-9]{3}))
            (?![0-9:/]|[.,-][0-9])
before    = the 14 characters in front of the candidate
MONEY     = (?<![A-Za-z])(rp|idr|usd|sgd|myr|\$)\.?SPACE*$       tested on `before`
NOT_CODE  = (?<![A-Za-z])((call|hub|hubungi|telp|tel|wa|info|rek|rekening|ref|
            kartu|card|no)(\.?SPACE*:)?|(ref|rek|no|telp|tel|hub)\.)SPACE*$
                                                               tested on `before`
AREA_CODE = \([+]?[0-9]{2,4}\)SPACE*$                          tested on `before`
AREA_OPEN = \([+]?$                                             tested on `before`, and
AREA_CLOSE= ^\)SPACE*[0-9]{3}                                   on the 8 characters after:
            both match means a 4-digit candidate is itself an area code
URL_PATH  = [A-Za-z0-9]\.[A-Za-z]{2,}/[A-Za-z0-9._~/-]*\z      tested on the 64 characters
                                                               in front of the candidate
YEAR_CTX  = ((jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec)[A-Za-z]*[-/]?|
            [0-9][-/])SPACE*$
            applies only to a 4-digit candidate between 1900 and 2099
SPACE     = [ \t\n\u000B\u000C\r\u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000]
score     = 1000 - (distance in characters from candidate start to the nearest
            CODE_WORD start) + (10 if the code has 6 digits)
result    = highest score, first one on a tie; spaces and dashes removed
```

The patterns use `[0-9]` and `[A-Za-z]`, never `\d`, `\w` or `\b`. Unit tests
run on OpenJDK but the phone runs Android's ICU regex engine, where those three
are always Unicode-aware: `\bpin\b` would fail next to a Chinese character on
the phone while passing on the JVM, and `\d` would match full-width digits on
the phone only. ASCII classes behave the same on both.

`\s` is also avoided, because ICU's `\s` includes NBSP and other Unicode spaces and the JVM's does not; `SPACE` lists them explicitly so both engines agree.

The corpus (`app/src/test/resources/sms-corpus.json`, 56 entries) is the
acceptance test. Twelve entries are real messages the owner supplied, with the
digits changed because the repo is public. A message the detector gets wrong in
the field is fixed by adding it to the corpus first.

## 6. The screen

One activity, two states. A language row sits at the top of both, so someone who
cannot read the current language can still change it. The restricted-settings
help at the bottom of "First open" is drawn here in its shown state; it appears
only under the condition in 4.3.

```
First open                           After setup
┌──────────────────────────────┐    ┌──────────────────────────────┐
│ OTPaste        [Bahasa: ID ▾]│    │ OTPaste        [Bahasa: ID ▾]│
│                              │    │                              │
│ Tinggal 2 langkah            │    │ ● Aktif. Menunggu SMS.       │
│                              │    │                              │
│ 1  Izin baca SMS masuk       │    │ Coba deteksi                 │
│    [ Izinkan ]               │    │ ┌──────────────────────────┐ │
│                              │    │ │ Paste SMS di sini        │ │
│ 2  Izin notifikasi           │    │ └──────────────────────────┘ │
│    [ Izinkan ]               │    │ Kode ketemu: 482913          │
│                              │    │                              │
│ Tombol Izinkan abu-abu?      │    │ Notifikasi hilang   [5 mnt ▾]│
│ Buka Info aplikasi, tap      │    │ Hapus clipboard     [Mati  ▾]│
│ titik tiga, lalu Izinkan     │    │                              │
│ setelan terbatas.            │    │ Versi 1.0.0                  │
│ [ Buka Info aplikasi ]       │    │ [ Cek update ]               │
└──────────────────────────────┘    └──────────────────────────────┘
```

| Element | Behaviour |
|---|---|
| Setup steps | A granted step shows a check (read out by TalkBack as `step_done`) and no button. Both granted: the screen switches to "After setup". Both are required, notifications included: the notification is the only sign of what was copied. Notifications count as granted only when the app's notifications are on and the `codes` channel (once it exists) is not blocked; otherwise Allow opens the app's or the channel's notification settings. A permission revoked later brings setup back |
| Restricted-settings help | Shown only under the condition in 4.3 |
| Status line | "Aktif. Menunggu SMS." when both permissions are held |
| Unused-app warning | Shown only while Android may pause the app; button opens that setting. Read with `PackageManagerCompat.getUnusedAppRestrictionsStatus` on every resume; the button starts `IntentCompat.createManageUnusedAppRestrictionsIntent` |
| Coba deteksi | Runs `OtpExtractor` on the pasted text as it changes. Shows the code or "Tidak ada kode di SMS ini." Nothing is saved |
| Notifikasi hilang | 1, 5 (default), 15 minutes |
| Hapus clipboard | Mati, 1, 3, 5 minutes. Default per spike (4.2) |
| Language picker | Ikut HP (default), English, Indonesia, 中文 |
| Updates | Section 7 |

**Look.** Material 3, follows the phone's light or dark theme, fixed colour
scheme seeded from cobalt `#1C49CF` (no dynamic colour, so the app looks the
same on every phone). The code in the notification and in "Coba deteksi" is set
in the monospace family with tabular digits. No illustrations, no onboarding
carousel. The launcher icon is an adaptive icon: a clipboard outline holding six
dots, cobalt on white, with a monochrome layer for themed icons.

### 6.1 Languages

| Tag | Resource folder | Picker label |
|---|---|---|
| system | - | Ikut HP / Follow phone / 跟随系统 |
| `en` | `values/` (default) | English |
| `id` | `values-in/` (Android's legacy folder name for Indonesian) | Indonesia |
| `zh` | `values-zh/` (Simplified) | 中文 |

The picker uses `AppCompatDelegate.setApplicationLocales`, with
`res/xml/locales_config.xml` so Android 13+ also lists the app under system
per-app languages. The chosen tag is also kept in the app's own preferences,
because below Android 13 a receiver started in a cold process does not get the
per-app locale: `SmsReceiver` builds its notification strings through
`AppLocale.wrap(context)`. On Android 13 and later `wrap` returns the context
unchanged, because the system already applies the per-app language there and a
language changed in system Settings would leave the saved tag stale. The
below-13 path cannot be run on this PC's emulator (API 35 only), so it is
covered by code review and stays a known untested path until someone reports on
an older phone.

### 6.2 Copy

Indonesian uses the words people say; loanwords in everyday use stay English.

| Key | en | in | zh |
|---|---|---|---|
| `status_active` | Active. Waiting for SMS. | Aktif. Menunggu SMS. | 已开启，正在等待短信。 |
| `setup_title` | 2 steps left | Tinggal 2 langkah | 还差 2 步 |
| `setup_title_one` | 1 step left | Tinggal 1 langkah | 还差 1 步 |
| `perm_sms` | Allow reading incoming SMS | Izin baca SMS masuk | 允许读取收到的短信 |
| `perm_notif` | Allow notifications | Izin notifikasi | 允许通知 |
| `allow` | Allow | Izinkan | 允许 |
| `step_done` | Done | Sudah | 已完成 |
| `restricted_help` | Allow button greyed out? Open App info, tap the three dots, then Allow restricted settings. | Tombol Izinkan abu-abu? Buka Info aplikasi, tap titik tiga, lalu Izinkan setelan terbatas. | “允许”按钮是灰色的？打开应用信息，点右上角的三个点，选择“允许受限制的设置”。 |
| `open_app_info` | Open App info | Buka Info aplikasi | 打开应用信息 |
| `notif_channel` | Copied codes | Kode yang di-copy | 已复制的验证码 |
| `notif_copied` | Copied. Just paste. | Sudah di-copy. Tinggal paste. | 已复制，直接粘贴即可。 |
| `notif_tap_to_copy` | Tap to copy. | Tap untuk copy. | 点一下即可复制。 |
| `notif_public` | Code copied | Kode sudah di-copy | 验证码已复制 |
| `notif_from` | from %s | dari %s | 来自 %s |
| `action_copy_again` | Copy again | Copy lagi | 再次复制 |
| `unused_warn` | Android pauses apps you have not opened for a few months. Turn that off for OTPaste so it keeps copying codes. | Android bisa menjeda aplikasi yang lama tidak dibuka. Matikan itu untuk OTPaste supaya kode tetap di-copy. | 安卓会暂停几个月未打开的应用。请为 OTPaste 关闭此功能，以便持续复制验证码。 |
| `unused_open` | Open settings | Buka setelan | 打开设置 |
| `try_title` | Try the detector | Coba deteksi | 试试识别 |
| `try_hint` | Paste an SMS here | Paste SMS di sini | 把短信粘贴到这里 |
| `try_found` | Code found: %s | Kode ketemu: %s | 识别到验证码：%s |
| `try_none` | No code in this message. | Tidak ada kode di SMS ini. | 这条短信里没有验证码。 |
| `set_notif_timeout` | Notification disappears | Notifikasi hilang | 通知自动消失 |
| `set_clip_clear` | Clear clipboard | Hapus clipboard | 清空剪贴板 |
| `set_clip_clear_warn` | Also clears anything you copied after the code. | Ikut menghapus apa pun yang kamu copy setelah kodenya. | 之后复制的内容也会一并清除。 |
| `off` | Off | Mati | 关闭 |
| `minutes` | %d min | %d mnt | %d 分钟 |
| `language` | Language | Bahasa | 语言 |
| `language_system` | Follow phone | Ikut HP | 跟随系统 |
| `version` | Version %s | Versi %s | 版本 %s |
| `update_check` | Check for update | Cek update | 检查更新 |
| `update_checking` | Checking… | Lagi cek… | 正在检查… |
| `update_latest` | You have the latest version. | Sudah versi terbaru. | 已是最新版本。 |
| `update_available` | Version %s is available | Versi %s tersedia | 有新版本 %s |
| `update_download` | Download | Download | 下载 |
| `update_downloading` | Downloading… %d%% | Lagi download… %d%% | 正在下载… %d%% |
| `update_install` | Install | Install | 安装 |
| `update_allow_install` | Allow OTPaste to install updates, then come back. | Izinkan OTPaste install update, lalu balik ke sini. | 请允许 OTPaste 安装更新，然后返回。 |
| `update_offline` | No connection. Try again when online. | Tidak ada koneksi. Coba lagi kalau sudah online. | 没有网络，联网后再试。 |
| `update_rate_limited` | GitHub is limiting requests. Try again later. | GitHub lagi membatasi. Coba lagi nanti. | GitHub 请求受限，请稍后再试。 |
| `update_rate_limited_minutes` | GitHub is limiting requests. Try again in %d min. | GitHub lagi membatasi. Coba lagi %d menit lagi. | GitHub 请求受限，%d 分钟后再试。 |
| `update_failed` | Could not check: %s | Gagal cek: %s | 检查失败：%s |
| `update_download_failed` | Download failed. Try again. | Download gagal. Coba lagi. | 下载失败，请重试。 |

`set_clip_clear_warn` is shown only if the spike finds that ownership of the
clip cannot be verified. `notif_public` is the lock-screen version of the
notification (`VISIBILITY_PRIVATE`), shown when the phone hides sensitive
notification content on the lock screen; it carries no code. With "show all
content" Android shows the full notification there, code included, as it does
for the SMS itself. The `%s` in `update_failed` is a short
technical reason that is not translated (`HTTP 404`, `no APK in release`,
`bad version tag`, `TLS error`, `network error`).

## 7. Updates

```
App opens (at most one automatic check per 24 h; only an UpToDate or Available
answer counts, so a failed check is retried at the next start), or "Cek update" is tapped
   │  GET https://api.github.com/repos/dickofn/otpaste/releases/latest
   │      Accept: application/vnd.github+json     no token
   │      User-Agent: OTPaste/<versionName>      (not the default, which names the phone)
   ▼
UpdateState      (plus Checking while the request runs)
   ├─ UpToDate        tag_name <= installed versionName
   ├─ Available       newer tag AND an asset whose name ends ".apk", served from
   │                  https://github.com/dickofn/otpaste/releases/download/ (else Failed)
   ├─ Offline         UnknownHostException, ConnectException, NoRouteToHostException,
   │                  or SocketTimeoutException before the response started
   ├─ RateLimited     403 or 429; carries the minutes until X-RateLimit-Reset
   │                  (rounded up, at least 1) when the header is there and
   │                  says 60 or less; more means a wrong clock, so no minutes
   └─ Failed(reason)  anything else, including 404 and a release with no APK
        never reported as "up to date"

Available ─▶ Download ─▶ cacheDir/updates/otpaste-<v>.apk (old files deleted)
          ─▶ canRequestPackageInstalls()?  no ─▶ open "install unknown apps" for this app
          ─▶ ACTION_VIEW on a FileProvider uri ─▶ Android's installer screen
```

| Compared with Sisaldo | Sisaldo | OTPaste |
|---|---|---|
| Paths | EAS Update + GitHub APK | GitHub APK only |
| Repos | private source + public release repo | one public repo |
| Code | `src/update`, 1,842 lines with tests | `update/`, about 250 lines |
| HTTP | `fetch` | `HttpsURLConnection` + `org.json`, no library |

Release notes are not shown in the app; the version number is enough, and the
notes live on the release page. Granting "install unknown apps" kills the app on
some Android versions, so on every resume the update section checks for an
already downloaded APK of a newer version and offers "Install" straight away
instead of starting over. The same scan deletes every file there that is not a
complete APK newer than the installed version (an installed update's APK, older
ones, `.part` leftovers), and runs off the main thread. A check that finds a
version newer than the downloaded APK drops that APK, and a new check clears a
failed download's message so its own result shows.

Version comparison is numeric on `major.minor.patch`; a tag that does not parse
is `Failed`, not `UpToDate`. A `-suffix` marks a pre-release, which sorts below
the same version without one (`1.0.1-rc1 < 1.0.1`); two suffixes on the same
version compare by SemVer 2.0 precedence (dot-separated identifiers, digit runs as
numbers, so `rc2 < rc10` and `rc.2 < rc.10`). A rate-limited check shows `update_rate_limited_minutes`
when GitHub sent `X-RateLimit-Reset`, and `update_rate_limited` otherwise. The 404 rule comes from Sisaldo, where a 404 once
hid ten releases behind "up to date" (`Sisaldo/src/update/github.ts:24`).

## 8. Releases

```
git tag v1.0.1 && git push origin v1.0.1
   ▼
.github/workflows/release.yml
   ├─ ./gradlew testDebugUnitTest
   ├─ ./gradlew assembleRelease     versionName from the tag, R8 on,
   │                                signed with the keystore in repo secrets
   └─ gh release create v1.0.1 otpaste-1.0.1.apk --generate-notes
```

| Secret | Holds |
|---|---|
| `KEYSTORE_BASE64` | the release keystore, base64 |
| `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | its credentials |

The keystore is created once, lives outside git (`keystore/` is ignored), and
the owner keeps a backup: losing it means no installed copy can ever update.
`.github/workflows/test.yml` runs the unit tests on every push and pull request.

## 9. Code layout

```
app/src/main/java/io/github/dickofn/otpaste/
  detect/OtpExtractor.kt        pure Kotlin
  sms/SmsReceiver.kt            intake
  sms/SmsParts.kt               pure: join multi-part bodies
  sms/ClipboardWriter.kt        sensitive clip write
  sms/CodeNotifier.kt           channel + notification
  sms/CopyAgainReceiver.kt      "Copy lagi"
  sms/CopyActivity.kt           only if the spike needs the fallback
  sms/ClipboardCleaner.kt       alarm + receiver
  settings/Prefs.kt             SharedPreferences: timeouts, language, last check,
                                silent-denial flags
  settings/AppLocale.kt         picker + wrap(context)
  update/Semver.kt              pure
  update/ReleaseParser.kt       pure, JSON string in
  update/UpdateChecker.kt       HTTP + UpdateState
  update/ApkDownloader.kt
  update/ApkInstaller.kt
  ui/MainActivity.kt
  ui/PermissionState.kt         pure
  ui/SetupScreen.kt  ui/HomeScreen.kt  ui/UpdateSection.kt  ui/Theme.kt
```

## 10. Risks

| Risk | What it looks like | Handled by |
|---|---|---|
| Background clipboard write refused | Notification shows, paste gives the old clipboard | Spike first (4.2), tap-to-copy fallback |
| Restricted settings for sideloaded apps | "Izinkan" does nothing | Setup help (4.3) |
| Play Protect warns on an SMS-reading APK | Warning during install | README explains; source is public |
| Battery optimisation delays the receiver | Code arrives late on some OEM phones | `SMS_RECEIVED` is exempt from background limits; README notes OEM settings if it happens |
| Detector misreads a message | Wrong or no code | Coba deteksi, corpus entry, patch release |
| Lost keystore | No more updates for installed copies | Owner backup, said in the release task |
| Android pauses the unused app | Set up once and never opened: Android 11+ revokes the SMS permission, 12+ hibernates the app, copying stops silently | Home screen warning with a button to that setting (section 6), shown only while the restriction is on |

## 11. Where things stand

| Piece | State | Waiting on |
|---|---|---|
| SMS intake technique | ✅ proven in Sisaldo | - |
| Detection rules | ✅ 56 of 56 on the corpus in Kotlin (28 by JS reference, 2 added in Task 3, 11 added for 1.0.1, 9 added for issues #10 to #12, 6 added in their review) | - |
| Background clipboard write | ✅ works on the emulator, API 35 (`docs/spike-clipboard.md`) | Owner's phone check |
| Screen, languages, copy | ✅ built and checked in 3 languages, light and dark | - |
| Updater and release | ✅ v0.9.0 updated to v1.0.0 in the app on the emulator | - |
| Release keystore and repo secrets | ✅ created; owner keeps the backup | - |
| App code | ✅ v1.0.0 released | - |
| Sideload on Indonesian phones | ❌ Android developer verification | Owner registers package and key |
