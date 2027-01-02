---
id: twin-blur-restore
status: done
created: 2026-12-28
branch: liquid-floating-rail
---
# Twin: Restore dock translucency and search capsule glass

## User report (verbatim, 2026-12-28, after installing 1.0.12)

"1. 사이드 독바 아래 아이콘 투과되는게 없어졌어. 돌려놔.

2. 검색 알약에도 글래스 효과가 있었던거 같은데(실시간이 아니라 구워놓은 상태 한장만 쓰는거) 없어졌어 돌려놔"

## Captures

- `~/workspace/user/files/30929_11_yt19.jpg` — search open, capsule without
  glass effect.
- `~/workspace/user/files/30927_12_olqy.jpg` — home page swipe, side dock.
- `~/workspace/user/files/30931_13_sfet.jpg` — home page 2, side dock no
  longer transmits icons behind it.

## Goal

- Restore the side dock's translucency so icons behind it show through, as
  before 1.0.11/1.0.12.
- Restore the search capsule's glass effect (the baked single-image glass,
  not a live effect), as before.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no added per-frame cost beyond pre-1.0.11 behavior. If a
  surface cannot fit, say so in the commit message instead of silently
  dropping or shipping an expensive version.
- Version 1.0.13. CHANGELOG entry with `<!-- beta N -->` tag and an Added
  bold title whose three languages total 40 characters or less. roadmap.json
  section for the version. New strings need Korean and Chinese translations.
- Grep tests for stale expectations; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.

## Implementation notes

The side dock combines the existing pager recording with the visible wallpaper
and uses its former 1.9 dp frost. The posted results scene still starts from
the original wallpaper and includes the dock. The rail never samples itself.

Before 1.0.11 the capsule used a live glass modifier. This version draws that
recipe once at the settled capsule bounds with the 1.0.12 black-to-clear tint.
Only the glass becomes an image. The field and controls remain interactive.
Dismissal releases the picture, and a layout change such as unfolding can
replace it. Safe Mode, missing effects or a failed capture keep the gradient
and trim. Reduce Transparency keeps the solid fill.
