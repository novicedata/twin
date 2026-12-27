---
id: twin-folder-blur
status: done
created: 2026-12-28
branch: liquid-floating-rail
---
# Twin: Folder-open blur matching iOS + side dock fade scope

## User request (verbatim, 2026-12-28)

"아이폰 보면 기본 블러모드 일때 폴더 진입하면 살짝 블러가 더 걸리는거같아서 자연스러운데(이건 내 추정일뿐)

내껀 오히려 역으로 블러가 훨씬 많이 풀려버려서 이상해.

아이폰 기본 배경과 블러모드 일때 폴더 진입 영상을 줬으니까 내 폴더 진입 영상도 줬고.

기본 블러모드일때 내 배경 블러 정도가 ios와 다르다면 수정해주고 아니라면 폴더 열었을때 배경과 폴더판 안의 배경 블러 정도 ios와 똑같이 바꿔줘.

그리고 앱보관함 들어갈때 페이드아웃으로 없어지는건 글래스와 사이드독바 띠를 말한거고, 사이드독바 안의 앱은 똑같은 강도로 블러 처리되는거야."

## Reference media

- `~/workspace/user/files/30940_5_ot0w.jpg` — iPhone home, blur wallpaper mode.
- `~/workspace/user/media_library/video/6e/6e1629f87948c408d70cddad05190e1f44d0e63d29593c3f769279d1ed0c06d0.mp4`
  — iOS folder entry in blur wallpaper mode.
- `~/workspace/user/media_library/video/e2/e230a032f30f38884bdd679b1ae544513f14e9082bb27fb14ee3cbb7cd4d6382.mp4`
  — user's Twin folder entry showing blur releasing too much.
Extract frames from both videos and compare blur levels: home background,
background behind open folder, background inside folder panel.

## Goal

- Determine from the references whether Twin's blur-wallpaper strength itself
  differs from iOS; if so, fix that. If not, make the background blur when a
  folder is open (both outside and inside the folder panel) match iOS.
- App Library entry fade-out applies only to the side dock glass and its
  band/rim; apps inside the side dock keep the same blur strength as other
  home apps instead of fading.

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

## Measurements and decisions for 1.0.15

I extracted both recordings at 0, 0.85, 2.30 and 4.00 seconds. The comparisons
below use Home at 0 and the settled folder at 4.00. Blur values are estimated
Gaussian standard deviations in recording pixels. Compression, occlusion and
the integer radii in the wallpaper cache limit precision.

- **iPhone Home.** The still has distinct bright edges along the same wallpaper
  folds that are soft in the recording. I removed its black side margins,
  aligned the visible wallpaper to 750 × 1334 and excluded the UI. Fitting
  blurred luma against the video over the exposed folds at y 506–1039 gave
  about 47–49 px and a brightness multiplier near 0.93. Twin targeted 37.5 px
  and 0.90 at this width. Use 48/750 of the visible short edge and 0.93 in the
  existing three box passes and dim step.
- **iPhone folder.** From the visible Home frame to the open folder, the
  surround fits about 17.5 px of extra blur. The gaps at x 275–303 and
  450–475 inside the panel fit about 17.5 px too. The empty lower panel at
  x 125–625, y 760–942 retains about 72% of the blurred luma plus 37, while
  the surround retains about 72% plus 10. Keep the separate glass tints and
  the existing 17 px scene blur. Adding variances gives a wallpaper target
  of about 51 px, with the foreground apps receiving only the scene blur.
- **Twin folder.** In the 1080 × 1708 clip the wallpaper becomes sharper.
  After 2 px smoothing to suppress compression noise, the RMS luma gradient
  rose from 0.56 to 0.86 levels per pixel below the panel (x 31–1039,
  y 1280–1555) and from 0.31 to 0.62 inside (x 266–807, y 876–1194).
  The old field replaced the blurred wallpaper with the original before
  filtering the icons and widgets. Reuse the cached Home image under the
  foreground and let the panel capture the same quarter-size field once.
  The fallback lens also uses the visible wallpaper. Keep the existing
  solid and clear folder strength on a sharp Home.
- **App Library.** Fade the side dock glass and rim together. Keep the apps
  visible through arrival and apply the outgoing Home pane's four blur
  steps in both wallpaper modes. The bottom bar keeps its existing motion.
  The glass capture excludes the apps. Its bitmap fades directly while the
  small padded icon layer replaces the full-size dock compositing buffer.
  Safe Mode and runtimes without render effects follow Home's unfiltered
  fallback. CI handles builds, lint and tests.
