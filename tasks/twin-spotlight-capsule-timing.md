# Twin search capsule black-hold timing

## User report (2027-01-01, verbatim)

"뭔가 갑자기 탁 하고 생기는 느낌인데... 코덱스 시켜서 어느정도가 적정선인지. 그리고 니가 코드 수정 제대로한건지 확인시켜서 수정해. 전처럼 애니메이션은 건드리면 안되는거 알지 코덱스 하이"

Reference video (the user's own recording of the current build, 1.0.21):
`~/workspace/user/media_library/video/e7/e72706b1bdba4c74a64b7226d042f4baf4b62acc54551669cbad697c04847903.mp4`

## Background

- 1.0.19 restored the 1.0.17 droplet drop animation and faded only the
  search capsule (not the grey results panel) from black to glass over the
  whole descent.
- The user then asked Hime directly: hold black until 90% of the descent,
  touch nothing else. Hime changed only `spotlightBlackAlpha` in
  `Spotlight.kt` (hold end .9f) plus test expectations, shipped 1.0.20.
  First CI failed because `HomeGlassTest` also pinned the old timing;
  Hime fixed that test and re-pushed.
- On device the 90% hold made the glass appear abruptly ("갑자기 팍!").
  The user asked for 80%; Hime changed the hold end to .8f, updated both
  capsule tests, shipped 1.0.21.
- On device at 80% it still feels like it suddenly pops in ("갑자기 탁
  하고 생기는 느낌"). The video above shows the current behaviour.

## Task

1. Review Hime's 1.0.20/1.0.21 change for correctness: is the black-hold
   implemented properly, and is anything else affected that should not be?
2. Determine what hold timing / fade curve is the right level so the glass
   reveals smoothly without the abrupt pop, and apply it.

## Constraints

- The drop animation itself must not change: droplet geometry, travel,
  growth curves, spring, rebound, cover offset — all stay exactly as in
  1.0.19/1.0.21. Only the capsule's black-to-glass timing/curve may change.
- The grey results panel (motion, tint, blur, opacity) stays untouched.
- `LauncherScreen.kt` stays untouched.
- Resource budget: no extra blur, bitmap, or group opacity pass. State the
  frame/battery cost of the change in the commit message; if the right
  curve cannot be had within budget, say so there instead of silently
  shipping a more expensive version.
- Update every test that pins the old timing in the same push (grep first;
  `SpotlightCapsuleTest` and `HomeGlassTest` both pin it).
- Version bump to 1.0.22 with CHANGELOG Added entry (bold title across
  en/ko/zh totalling at most 40 characters, `<!-- beta 0 -->` tag) and a
  roadmap.json section for 1.0.22.
- No local build/test; verification is CI. Push directly to
  `liquid-floating-rail`, no PR. After pushing, fetch and
  `git reset --hard FETCH_HEAD` so the tree is clean, and report
  `git status --porcelain` empty.
- Read `~/workspace/shared-memory/MEMORY.md` before starting and update it
  directly before finishing with any new decision.
