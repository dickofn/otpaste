# Clipboard spike findings

Spec 4.2 asked three questions. The emulator has answered all three. The phone check is still pending.

**Tested on:** `pixel7` emulator, Android 15 (API 35), app targetSdk 36, Google Messages as the paste target. Date: 2026-12-03.

## Result

```
SMS arrives (app process cold, no pid)
   |
   v
SpikeSmsReceiver ---- setPrimaryClip("SPIKE-1601") ----> paste in Messages = SPIKE-1601   [BACKGROUND_WRITE = yes]
   |
   +-- notification "Copy lagi" --> broadcast --> setPrimaryClip("AGAIN-1887")
   |                                                paste in Messages = AGAIN-1887        [ACTION_WRITE = yes]
   |
   +-- read label back: right after write = false, from action = false, 15 s later = false  [OWN_CLIP_CHECK = no]
```

| Question | Result | Evidence |
|---|---|---|
| Does `setPrimaryClip` work from the SMS receiver with the app closed? | `BACKGROUND_WRITE = yes` | `docs/screens/spike-5-paste-result.png` pasted `SPIKE-1601`; log `write ok marker=SPIKE-1601` |
| Does the "Copy lagi" broadcast action write? | `ACTION_WRITE = yes` | `docs/screens/spike-8-paste-again-result.png` pasted `AGAIN-1887`; log `write ok marker=AGAIN-1887` |
| Can the app read its own clip label from the background? | `OWN_CLIP_CHECK = no` | log `OWN_CLIP_IMMEDIATE=false`, `OWN_CLIP_AFTER_ACTION=false`, `OWN_CLIP_LATER=false` (`OWN_CLIP_LATER` three times: alarm, and two explicit broadcasts) |

### Which branch of spec 4.2 the build follows

- `BACKGROUND_WRITE = yes`: copy immediately from `SmsReceiver`. No "Tap to copy" notification and no `CopyActivity` for the first copy.
- `ACTION_WRITE = yes`: the "Copy lagi" action is a broadcast to `CopyAgainReceiver`. It does not open an activity.
- `OWN_CLIP_CHECK = no`: clipboard cleanup would wipe whatever the user copied later, so it defaults to off and its label says so.

## How it was run

1. Spike receiver installed, `RECEIVE_SMS` and `POST_NOTIFICATIONS` granted with `pm grant`, app opened once (a never-opened app is in the stopped state and gets no broadcasts), then `am kill`. `pidof` printed nothing before the SMS.
2. `adb emu sms send 3456 "test"`. The receiver started a new process (pid 21089), wrote the clip, posted the notification and scheduled an alarm.
3. In Google Messages, long-press the compose box, tap Paste. Result: `SPIKE-1601`.
4. Killed the process again (`pidof` empty), tapped "Copy lagi" in the shade. The receiver started a new process (pid 23107) and wrote `AGAIN-1887`. Paste gave `AGAIN-1887`.

Log lines (only booleans and the generated markers, no message text):

```
17:17:31.601  sms received
17:17:31.608  write ok marker=SPIKE-1601
17:17:31.608  OWN_CLIP_IMMEDIATE=false
17:17:46.417  check received      (alarm set 14.8 s earlier)
17:17:46.417  OWN_CLIP_LATER=false
17:18:21.887  action received
17:18:21.892  write ok marker=AGAIN-1887
17:18:21.892  OWN_CLIP_AFTER_ACTION=false
17:18:43.841  OWN_CLIP_LATER=false   (explicit broadcast, Messages focused)
17:18:46.967  OWN_CLIP_LATER=false   (explicit broadcast, home screen focused)
```

Notes that matter for Tasks 4 and 5:

| Observation | Why it matters |
|---|---|
| The label read-back is `false` even right after our own write, inside the same receiver | This is consistent with Android's background clipboard-read restriction (Android 10+), so the label cannot be checked from a receiver. The spike had no focused-app positive control, so it did not prove the cause. "no" is the conservative branch either way. The spike logged only the boolean, so it cannot say whether the read returned null or a different label |
| `AlarmManager.set` (inexact) fired 14.8 s after scheduling, not 10 s | Any delayed work in the app must not assume exact timing. The second check was also repeated with explicit broadcasts (`am broadcast -n`), same answer |
| Android 13+ shows its own confirmation. After the SMS, a small clipboard overlay appeared bottom-left with the clip masked as dots (the sensitive flag worked): `docs/screens/spike-1-shade.png`. When pasting, a toast "Messages pasted from your clipboard" appeared: `docs/screens/spike-5-paste-result.png` | The system tells the user about the copy and the paste. The app does not need its own "copied" toast for the user to know |
| The clip was marked with `EXTRA_IS_SENSITIVE` and still pasted normally | The sensitive flag hides the preview only, it does not stop pasting |
| The app had to be opened once before it received SMS | Matches setup: the user opens OTPaste during setup |

Other screenshots: `spike-2-notification.png` (our "Copy lagi" notification), `spike-3-messages-open.png`, `spike-4-paste-menu.png`, `spike-6-shade-again.png`, `spike-7-paste-menu-again.png`, all in `docs/screens/`.

## Phone check (pending)

The emulator result above is what the build follows. If the owner's phone gives a different result, the affected branch in Task 4 is revisited.

Spike APK (git-ignored, not in the repo): `/home/dickofn/Projects/otpaste/.superpowers/spike-clipboard.apk`

Two steps for the owner to repeat on the phone:

| Step | Do | Record |
|---|---|---|
| 1 | Install the APK, open it once, allow SMS and notifications, then swipe it away from recents. Send an SMS to the phone. In any text box (Messages compose), long-press and tap Paste | Did it paste `SPIKE-xxxx`? |
| 2 | Pull down the notification and tap "Copy lagi". Paste again in a text box | Did it paste `AGAIN-xxxx`? |

Result: pending.
