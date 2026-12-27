---
id: twin-blur-wallpaper
status: done
created: 2026-12-28
branch: liquid-floating-rail
---
# Twin: Unified blur + blurred wallpaper option

## User request (verbatim, 2026-12-28)

"1. 갤럭시 시스템 최근 앱 사용 페이지와 기본 배경 페이지를 비교해서 블러 정도와 밝기를 추정해
2. 추정한 값을 모든 블러 사용 페이지(폴더, 위젯, 앱보관함)에 적용해. 다 똑같이 나오도록.
3. ios처럼 배경 화면 사용자화 기능 만들어서 배경화면 복제본에 그 블러 넣어서 최종 배경 만드는 기능 넣어줘. 블러 버전 or 원본 쓸 수 있게.
4. 이때 주의할 점은 기존 블러 들어가는 부분들은 블러 버전 배경 쓸때는 블러를 빼줘야해."

Follow-up clarification: the search-results grey panel (pull-down search)
also has blur; when the blurred wallpaper is in use, that panel's blur must
also be removed so blur is applied exactly once. The point of the feature is
blurring the home background itself, like iOS wallpaper customization.

## Reference captures (user's device)

- `~/workspace/user/files/30907_1_ljua.jpg` — Galaxy system recents page
  (blurred wallpaper behind cards).
- `~/workspace/user/files/30905_2_flft.jpg` — Twin app library (blur).
- `~/workspace/user/files/30903_3_4gf0.jpg` — Twin folder open (blur).
- `~/workspace/user/files/30901_4_i6sb.jpg` — Twin home page 2 (original
  wallpaper, no blur).
- `~/workspace/user/files/30916_5_34n8.jpg` — Twin wallpaper settings screen
  (배경화면 복제본), where the new option belongs.

## Goal

1. Estimate the Galaxy system recents blur strength and brightness change by
   comparing the recents capture against the original wallpaper capture.
2. Apply that estimate uniformly to every Twin surface that blurs the
   wallpaper (folder, widgets, app library, search panel, and any other
   frosted surface) so they all look the same.
3. Add a wallpaper customization option: bake that blur into the wallpaper
   copy to produce a final blurred background; user can choose blurred or
   original.
4. When the blurred wallpaper is in use, remove the live blur from surfaces
   that previously blurred the wallpaper (including the search panel), so
   blur is never applied twice.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: blur must not add per-frame cost beyond what exists today;
  baked wallpaper should reduce live blur work, not add to it. If a surface
  cannot fit the budget, say so in the commit message instead of silently
  dropping or shipping an expensive version.
- Version 1.0.11. CHANGELOG entry with `<!-- beta N -->` tag and an Added
  bold title whose three languages total 40 characters or less. roadmap.json
  section for the version. New strings need Korean and Chinese translations.
- Grep tests for stale expectations when behavior changes; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.

## Implementation notes

The Home and Recents captures are both 1248 px wide but have different crops.
On the exposed top margin, median grey levels were 234 and 185. After masking
icons and cards, fitting the exposed margins with a vertical offset gave a
Gaussian sigma of about 73–82 px and brightness of 79–80%. Twin uses 75 px
at the reference width and 80% RGB, scaled to the visible short edge.

Wallpaper Copy defaults to Original. The switch and Home editor share one
preference across screens. Each screen keeps its own sharp source. Loading
that copy produces a small frosted image on a worker thread. Glass, including
both search surfaces, reads it directly in either mode. In blurred mode the
same image is Home, so widget and library swipes skip the extra layer.
Without a readable copy Android still draws its own wallpaper and Twin
retains the foreground fallback. Verification is assigned to CI.
