---
id: twin-blur-fix
status: done
created: 2026-12-28
branch: liquid-floating-rail
---
# Twin: Fix blur regressions from 1.0.11

## User report (verbatim, 2026-12-28, after installing 1.0.11)

"문제 1. 검색 알약은 블러가 원래 없지않나? 그냥 위에는 검정 아래는 투명이었던거 같은데 이상해졌어.

문제 2. 검색 결과 회색 창이 투과를 해야한다니까 아이콘이나 위젯에 블러를 넣으라니까 그냥 회색이 더 진해져버렸어. 이방향이 아니야.

문제3. 폴더 아이콘, 사이드독바 모두 배경 블러 모드 적용안했는데도 적용이 되어서 나와.

문제4. 폴더 열면 배경 블러만 나와 이게아니라 기존처럼 아이콘, 위젯 있는 모든 요소 있는 배경에서 블러가 걸려 나와야지 이전처럼. 그냥 수치만 바꾸는거야 블러와 밝기 강도만.

지시내용: 위 내용들 반영 수정해주고 애초에 ios에서 배경화면 사용자화 할때 블러정도와 밝기 정도가 어느정도 걸리는지 찾아보고 그 수치로 변경 적용해줘"

## Captures

- `~/workspace/user/files/30919_6_2bhi.jpg` — search open: capsule looks
  wrong, results panel grey too strong.
- `~/workspace/user/files/30921_7_pwf3.jpg` — home: folder icons and side
  dock show blur even though blurred-wallpaper mode is off.
- `~/workspace/user/files/30923_8_as0z.jpg` — folder open: background shows
  only blurred wallpaper, home elements gone.

## Goal

- Fix all four problems above. In particular: surfaces that had no blur
  (search capsule) stay blur-free as before; the search results panel must
  transmit the blurred home elements behind it (icons/widgets visible
  through it, blurred), not become a stronger grey; folder icons and side
  dock must not show wallpaper blur when blurred-wallpaper mode is off;
  opening a folder blurs the full home scene (icons, widgets, everything)
  as before — only the blur/brightness values change.
- Estimate the iOS wallpaper-customization blur and brightness from the
  user's iPhone SE3 captures: `~/workspace/user/files/30926_9_r82x.png`
  (lock screen, original wallpaper sharp) and
  `~/workspace/user/files/30925_10_sbn3.png` (home screen, same wallpaper
  with iOS blur applied). Compare the two and apply those values. Estimation
  and value selection are yours; report what you measured and chose.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no added per-frame cost beyond pre-1.0.11 behavior. If a
  surface cannot fit, say so in the commit message instead of silently
  dropping or shipping an expensive version.
- Version 1.0.12. CHANGELOG entry with `<!-- beta N -->` tag and an Added
  bold title whose three languages total 40 characters or less. roadmap.json
  section for the version. New strings need Korean and Chinese translations.
- Grep tests for stale expectations; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.

## Implementation notes

[Apple’s iPhone guide](https://support.apple.com/guide/iphone/iph3d267104/ios)
describes the Blur switch without specifying a radius or brightness. I used
[the paired Home screens in iDownloadBlog](https://www.idownloadblog.com/2025/06/10/set-unblurred-home-screen-wallpaper-iphone/)
as a visual reference. In the 1920 × 1080 comparison, each screen is about
380 px wide. I aligned the two views of the mountain and forest and excluded
the hands, status indicators and dock. For each candidate Gaussian sigma I
fitted a brightness multiplier to the blurred source luma and compared mean
absolute error. The combined crop gave 19 px and 0.902. Individual regions
gave 16–22 px and 0.90–0.92. Compression, color changes and cropping limit
precision.

Twin uses 5% of the visible short edge for sigma and 90% RGB brightness.
At 1248 px this targets 62.4 px. The cached wallpaper uses the existing
three box passes. The folder uses the same target at the default panel
strength, converted to Android radius at quarter resolution using
[HWUI’s conversion](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/libs/hwui/utils/Blur.cpp).
The field includes the full Home foreground. In blurred mode the wallpaper
sits below the recorded foreground so the original can be used in the field.
The card samples that field and its dim without another blur.

Folder tiles and the dock sample the selected wallpaper. Spotlight filters
the original plus the pager and dock only inside results, retaining its
20 dp budget with 22% grey tint. The input uses a black-to-clear gradient.
Reduce Transparency keeps its solid fallback. CI handles builds and tests.
