---
id: twin-spotlight-swipe-folder-paging
status: done
created: 2026-12-31
branch: liquid-floating-rail
---

# Twin: Spotlight capsule swipe-down look, swipe frame stutter, folder page transition

## User request (verbatim, 2026-12-31)

"1. 위에서 아래로 스와이프하며 내려오는 검색알약 원래 아예 검정이었다가 도착할때쯤 서서히 아래는 지금처럼 투명 글래스, 위에는 검정이지 않았나?? 지금은 아예 원 모양 그대로 작아진채로 내려와서 이상해.

2. 스와이프간 프레임 버벅임이 있는지 봐줘.

3. 폴더안에서 아이콘 꾹누르고 페이지간 이동할때 저렇게 애니메이션없이 페이지만 딱딱 바뀌는게 아니라 아이폰처럼 페이지가 옆으로 스와이프되는 느낌이어야해 코덱스 하이 시켜"

## Reference media

- `~/workspace/user/media_library/video/23/23e9879e4ecc7e884e6cbd5d946e7ae868865479de538c18f71166bc60652572.mp4`
  — Spotlight search capsule pulled down from top (problem 1, 2).
- `~/workspace/user/media_library/video/26/265ddd41aab04bc944930ea75641d5251f0c98e169a3019866b88dc7a9560ee6.mp4`
  — folder icon long-press drag across folder pages; pages snap instantly
  with no slide animation (problem 3). Frames also show the long-press
  context menu staying visible during the drag.

## Goal

1. Restore the search capsule's swipe-down appearance: originally fully
   black while descending, then near arrival gradually becoming the current
   look (transparent glass below, black above). Currently it descends as a
   small circle shape, which looks wrong.
2. Check whether there is frame stutter during the swipe (both the capsule
   pull-down and folder paging), find the cause in code, and fix it within
   the resource budget. Report what was measured/found.
3. When dragging an icon inside a folder across pages, the page change must
   feel like iOS: the page slides sideways with animation, not an instant
   snap swap.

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

## 1.0.18 implementation and recording review

- The 6.798 s clip contains 754 frames of horizontal Home and App Library
  swipes. The upper centre stays clear throughout. It provides no timing
  sample for Spotlight. At Library entry the Home icons held between
  4.1542, 4.1962, 4.2296 and 4.2633 s (42, 33 and 34 ms). I compared
  consecutive decoded frames in the icon grid, excluding the touch marker
  and side dock. The median video frame interval was 8.33 ms.
- The folder clip has 926 frames over 8.887 s. The grid changed between
  adjacent frames at 3.818–3.842, 4.351–4.359, 5.293–5.301 and
  5.784–5.809 s without intermediate positions. The menu stayed open.
  The code jumped directly to each page after a 500 ms hold. The recording
  alone cannot establish GPU cost or identify dropped app frames.
- Spotlight previously scaled from a 24 dp dot with the finished glass
  visible. The capsule now follows the panel scale and stays black through
  65% of the spring, then reveals the existing glass and live controls.
  The transform handles clipping so the second layer can fade one solid
  fill. The single capture and results blur are unchanged. Settings aliases
  and package categories are no longer loaded for an empty search.
- Library suggestion refresh now ranks in the background and reuses the
  other sorted categories. This removes work at entry. The capture cannot
  prove which operations caused the recorded stalls.
- Folder edge holds start a 260 ms pager slide every 500 ms. The drop
  follows the destination as soon as the hold succeeds. Moving away or
  releasing cancels future holds and allows the slide to finish. Reduce
  Motion keeps immediate turns. Pickup dismisses the menu and pauses
  paged icon jiggle. Window bounds are resolved on demand. No second
  pager, blur pass, bitmap capture or polling loop was added.
- Builds and tests are delegated to CI. Device frame times after these
  changes remain unmeasured.
