# Twin: Replace icon assets with Apple official iOS 27 set

## User request (verbatim)

"응 방금 뽑은 아이콘들 전부 재매칭해서 적용해줘 기존 꺼에서 대체"

## Context

- Apple official Figma UI Kit light icons (47) extracted to
  `~/workspace/icons27-apple/light-b64/<name>.b64` (512x512 PNG, base64 text).
  Names: airdrop appstore books calculator calendar camera clock contacts
  facetime files findmy fitness freeform games health home imageplayground
  itunesstore journal keynote mail maps measure messages music news notes
  number pages passwords phone photos podcasts preview reminders safari
  settings shortcuts siri stocks tips translate tv voicememos wallet watch
  weather.
- The previous Figma community file's Camera was the old design; the Apple
  official Camera is the new lens design. That mismatch is why this replaces
  the set.
- Dark icons were extracted too but are NOT to be applied.

## Goal

- Replace the existing icons27 assets with the Apple official light set and
  re-match package substitutions so every app that had a substitution keeps
  one, now with the official artwork. Camera must show the new lens icon.
- Assets with no counterpart in the official set (e.g. previous community
  additions) — keep or remove is your judgment; state what you did in the
  commit message.
- Clock and Calendar stay live-drawn as before (do not substitute static
  artwork for them).

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no extra runtime cost; icons are baked once at load.
- Version 1.0.10. CHANGELOG entry with `<!-- beta N -->` tag and an Added
  bold title whose three languages total 40 characters or less. roadmap.json
  section for the version. Bump SavedIcons.FORMAT if icon rendering changes.
- Removing/renaming assets: grep tests for stale expectations and fix in the
  same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.
