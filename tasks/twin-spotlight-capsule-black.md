---
id: twin-spotlight-capsule-black
status: done
created: 2026-12-31
branch: liquid-floating-rail
---

# Twin: Spotlight capsule black-to-glass only, keep existing animation

## User request (verbatim, 2026-12-31)

"아니 이전 애니메이션은 그대로 두고 검색알약(회색 검색 결과창 말고)만 검정색이다가 서서히 바뀌어야지;;;

코덱스 지금 토큰 없거든 3시에 다시시켜"

Context: 1.0.18 changed the swipe-down Spotlight descent so it stays black
through 65%. The user's video shows the whole search surface (including the
grey results panel) turning into a big black blob during descent. That is
not what was asked.

## Reference media

- `~/workspace/user/media_library/video/7f/7fafa9ca0a242ccf6c8f7a1721ee05b81aac59dff4d36adee77cec633a48cb0f.mp4`
  — 1.0.18 behavior: during pull-down the entire search area becomes a large
  black rounded shape covering the results panel, then reveals.

## Goal

- Keep the previous (pre-1.0.18) descent animation exactly as it was.
- Only the search capsule itself (not the grey search results panel) starts
  black during descent and gradually transitions to its current look
  (transparent glass below, black above) as it arrives.
- The results panel behavior must be unchanged from before 1.0.18.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no added per-frame cost beyond current behavior. If a
  surface cannot fit, say so in the commit message instead of silently
  dropping or shipping an expensive version.
- Next patch version after current HEAD. CHANGELOG entry with
  `<!-- beta N -->` tag and an Added bold title whose three languages total
  40 characters or less. roadmap.json section for the version. New strings
  need Korean and Chinese translations.
- Grep tests for stale expectations; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.

## 1.0.19 implementation

- At 1.225–1.300 s the recording shows a wide black capsule above the
  suggestions. In 1.0.18 the capsule used the panel's scale from the start.
  Restore the 1.0.17 drop from a 24 dp dot, the cover offset, independent
  width and height curves, and spring overshoot. The results panel keeps
  its own scale, fade, gap, and blur.
- The capsule fades in black over the original first 1/12 of progress.
  The black fill then eases away to reveal the existing glass and field
  by arrival. Predictive back keeps the glass visible. Reduce Motion
  keeps its original fade.
- The transformed capsule clips the fill. The second layer retains the
  field and glass so only the outer draw changes during the fade. The
  single glass capture stays at the resting bounds. No extra layer, blur,
  or bitmap is needed. Device frame times remain unmeasured.
- Restored the recorded drop measurements and added regression coverage
  for the color transition, reversal, and separate results fade. Build
  and test execution are left to CI.
