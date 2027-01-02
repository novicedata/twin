# Twin: Folder glass calibration + blur-mode fixes

## User request (verbatim, 2026-12-28)

"1. 검색 알약이 블러모드 배경 쓸때에 블러모드 아닌 배경은 비추고 있음. 수정해줘

2. ios폴더 사진인데, 현재 내 폴더와 달라. ios폴더판의 밝기나 틴트, 상자 띠 표현, 투과정도, 검은 띠, 굴절 정도 등 모든 요소 확인하고 수치 수정해줘(이 때 이 값 수치를 쓰는 종속 요소가 있는지 보고 그거랑은 분리해야해. 예를 들어 이 수치를 사이드독 글래스가 쓰고있다면 그것도 변하니까.그러면 안돼.)
 - 주의사항: 폴더 판은 실시간으로 변경하면 버벅이니까 지금 소스코드처럼 고정 값으로 한번 구워두고 쓰는걸로

3. 폴더판이 아니라 폴더 아이콘의 빛표현, 투과정도, 띠표현(있으면) 등 2처럼 확인하고 수정해줘

4. 블러 배경 모드일때 보관함 페이지 갈때 앱이 블러처리가 안돼. 기본 모드에서는 되거든.

5. 기본 모드, 블러모드 모두 앱보관함 들어갈 때 사이드독이 그냥 띡 하고 없어지는데, 진입 정도에 따라 서서히 없어지고 나타나게 해줘."

## Reference media

- `~/workspace/user/files/30933_0_vh7u.jpg` — Twin search capsule in blur
  wallpaper mode showing the non-blurred background (problem 1).
- iOS folder videos (user's iPhone): the three mp4 files under
  `~/workspace/user/media_library/video/4d/4dd1eb1b2eeec5c009d12648dbb16aa9c13314fe37e8b07160c7df6f6cfda715.mp4`,
  `~/workspace/user/media_library/video/a7/a717a9fce7fbffd312871285dd7ba3413c8a6da58dc8df453432316b4e31a51e.mp4`,
  `~/workspace/user/media_library/video/6e/6e1629f87948c408d70cddad05190e1f44d0e63d29593c3f769279d1ed0c06d0.mp4`.
  Extract frames to measure folder panel and folder icon glass values.

## Goal

- Fix all five items above. For items 2 and 3, measure every glass element
  (brightness, tint, rim/band rendering, translucency, dark band, refraction)
  from the iOS folder reference and adjust Twin's values to match. Check for
  dependent elements sharing those values (e.g. side dock glass) and separate
  them so only the folder changes. Folder panel stays baked once with fixed
  values, not live, to avoid stutter.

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

## Calibration notes for 1.0.14

The two 750 × 1334 recordings supply the measurements at 2 px per point.
The 1080 × 1708 recording shows Twin's Library transition, including the
sharp outgoing icons and the dock overlapping the incoming apps at 2.79 s.

- In 6e, compare Home at 0 s with the open folder at 0.80 s and 2.30 s.
  Exclude the title, labels and foreground apps. The empty lower card at
  x 121–634, y 761–943 fits Y′ ≈ 0.72 Y + 37, with Y on a 0–255 scale.
  The uncovered surround fits 0.73 Y + 9. The gaps between app columns
  fit a Gaussian sigma near 17 px. The card retains about 0.78–0.83 of
  the source chroma. Use a neutral #858585 wash at 28% and 1.10 saturation.
- The first card's side troughs reach 47 and 72 against interior values
  of 109 and 136. The second reaches 36 and 56. Use a 0.5 dp side line
  at 60% black. The first card's top and bottom peak near 214 and 231
  over interiors near 124 and 108. Most of that light falls off within
  2–3 px, with a softer shoulder extending roughly 16 px. The yellow and
  magenta at the top edge come from the app row roughly 60–80 px below.
  A 20 dp band and 60 dp lens strength approximate that bend with Twin's
  circular displacement curve.
- In 4d, compare the unoccupied strip near x 350–400 at 0 s with the
  moving tile at 4.20–4.40 s. Across dark, middle and bright areas the
  approximate luma pairs are 50→70, 140→147 and 194→193. Use #B4B4B4 at
  15% with a modest chroma lift. The 120 px tile has a one-pixel side
  groove, two-pixel highlights and about 10–12 px of softer light. The
  dark wallpaper fold turns back into the tile near its lower-right
  corner over about 20–25 px. Scale the lens band and strength with the
  tile side at 20% and 36%. No additional tile blur pass is needed.

These are estimates from compressed frames. The source positions under
the rims are partly occluded, so the lens parameters are approximate.
