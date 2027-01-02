---
id: twin-folder-plate-fade
status: done
created: 2026-12-29
branch: liquid-floating-rail
---
# Twin: Delay baked folder plate appearance (option ①)

## User request (verbatim, 2026-12-29)

"폴더 열때 한번 구워놓은게 커져가지고 뭔가 어색하거든 누가봐도 미리 구워놓은게 보여서??

자원 최대한 안쓰고 자연스레 보여지는 방법이나 뭐 그런 시각적 치트가 있을까. 아이디어만 물어봐줘 코덱스 하이"

Then, after seeing the idea list:

"음 우선 1번안으로 시켜줘 당연히 블러모드, 일반모드 일때 따로 다른 이미지 써야하는거 알지"

## Chosen option (Codex idea ①)

Apply a separate alpha curve to the baked plate image only:
- progress 0–50%: baked image nearly invisible
- progress 50–90%: fades in gradually
- progress 90–100%: fully shown

Icon and plate scale animation stays as is. No extra bitmap, no extra
blur/refraction. Known trade-off (accepted by user): rim and glass light
fade together with the image, so early frames may look like icons growing
in mid-air.

## Goal

- Implement option ① for folder opening (and closing / predictive back in
  reverse, using the same progress curve).
- Blur wallpaper mode and normal mode must each use their own baked image
  (user emphasized this). Verify the plate baked/shown in each mode is the
  one for that mode, and the fade applies to whichever is active.

## Constraints

- Read `~/workspace/shared-memory/MEMORY.md` before starting; update it with
  new decisions before finishing.
- Resource budget: no added per-frame cost beyond current behavior (alpha
  curve only). If something cannot fit, say so in the commit message instead
  of silently dropping or shipping an expensive version.
- Next patch version after current HEAD. CHANGELOG entry with
  `<!-- beta N -->` tag and an Added bold title whose three languages total
  40 characters or less. roadmap.json section for the version. New strings
  need Korean and Chinese translations.
- Grep tests for stale expectations; fix in same push.
- No local build/test; push directly to liquid-floating-rail, CI verifies.
  After push: fetch + reset --hard FETCH_HEAD, confirm clean tree, report.
