# Twin: Folder icon layout vs open layout + in-folder drag between pages

## User request (verbatim, 2026-12-30)

"1. 폴더 아이콘에있는 폴더 배열과 폴더 열었을때 내부 배열이 다름. 특히 홈페이지와 다르게 폴더 안의 아이콘들 간의 빈칸이 없어야함.

2. 폴더 안에서 아이콘을 폴더 내 페이지에서 옮기고 싶은데 그게 안되고 폴더 끝에 아이콘 가져다대면 옆 페이지로 넘어가는게 아니라 폴더 밖으로 나가짐

코덱스 하이 시켜"

## Reference media

- `~/workspace/user/media_library/video/b9/b98877295d6387207c0ab551cfbce83b88e757dbde2928d16d7dd06e018e027d.mp4`
  — user's Twin recording. Frames show: folder icon mini-grid vs open folder
  page 1 arrangement differ; folder page 2 (CGV, Coupang); long-press menu;
  dragging CGV to the folder edge exits the folder to home instead of moving
  to the folder's next page.

## Goal

1. The mini-grid arrangement inside the folder icon must match the open
   folder's internal arrangement. Unlike the home page, icons inside the
   folder must have no empty slots between them (packed in order).
2. Dragging an icon inside an open folder: holding it at the folder's edge
   must move to the folder's next/previous page (so the icon can be moved
   between folder pages), not exit the folder to home. Moving an icon out
   of the folder entirely should still be possible in a deliberate way if
   it already exists; do not break existing drag-out behavior beyond what
   this fix requires — report in the commit message how drag-out works now.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no added per-frame cost beyond current behavior. If a
  surface cannot fit, say so in the commit message instead of silently
  dropping or shipping an expensive version.
- Next patch version after current HEAD. CHANGELOG entry with
  `<!-- beta N -->` tag and an Added bold title whose three languages total
  40 characters or less. roadmap.json section for the version (note: parser
  section limit was removed in 03f1ffa6). New strings need Korean and
  Chinese translations.
- Grep tests for stale expectations; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.
