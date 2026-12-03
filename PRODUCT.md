# OTPaste

Written from the owner's brief on 2026-12-03, without an interview. Lines marked
(inferred) are the builder's reading of that brief, not something the owner said.

## What it is

An Android app that copies the one-time code out of an incoming SMS straight to
the clipboard, fully on the device.

## Why it exists

The owner's words: "the default android message otp detector sucks". The Copy
button in Android's Messages app appears only when Google's detector recognises
the message, and Indonesian bank SMS often defeat it.

## Who uses it

- The owner, on their own phones, many times a day: bank and marketplace OTPs.
- Anyone who finds the public GitHub repo and installs the APK (inferred):
  mostly Indonesian Android users, plus English and Chinese speakers.

## Platform

android

## What success looks like

The code is on the clipboard by the time the user is back in the app that asked
for it. The user never opens OTPaste after setup, except to update.

## Product principles

- The app is invisible when it works. One screen, no feature pile.
- Nothing about an SMS is stored or sent anywhere.
- A wrong or missing code is always explainable by one short rule, and fixable
  with one more test case.
- Copy uses the words people say: Indonesian keeps loanwords like copy, paste,
  update, download (see the copy table in the design spec).

## Anti-goals

- No history of past codes.
- No cloud, account, analytics or ads.
- Not a replacement SMS app.

## Languages

English, Indonesian, Simplified Chinese, with an in-app picker. More can be
added later.

## Mode

Operate. Scanability and native Android expectations outrank expression.
