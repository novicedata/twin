---
id: twin-icon-grey-video
status: done
created: 2026-12-27
branch: liquid-floating-rail
---
# Twin icons still grey (owner video)

## Problem (owner's words, 2026-12-27)

The owner installed 1.0.4 and sent a screen video: the icons are still grey, the same as before. Watch the video itself first:

~/workspace/user/media_library/video/46/4636aa6afcc7410af9dca75864ec6f2b283f0c2b815a172df9a69750ff2dc802.mp4

Extract frames from it and look at them before diagnosing. The depth gradient was designed so the top of the icon keeps its original colour and the grey shade grows toward the bottom; on the device the whole icon reads grey instead.

## Goal

Icons show their original colour at the top with the shade growing toward the bottom, as in the video's expectation. The whole icon must not read grey. The icon-fill behaviour (glyph enlarged from the centre until no empty space, then light) must keep working.

## Constraints

- Do not change the glass light's bottom shade value (.085); the owner explicitly said to leave the bottom shade alone.
- Resource budget: no per-frame work. Icon baking happens at load; keep it there. If part of the goal cannot be met inside that budget, say so in the commit message instead of quietly dropping it or shipping an expensive version.
- LauncherScreen.kt: do not edit it. Its giant capture lambda has produced ART VerifyError crashes from capture-set changes; route around it.
- Version: bump to 1.0.5. CHANGELOG [1.0.5] section with an Added heading (WhatsNewTest requires it) and a `<!-- beta N -->` tag on the line. roadmap.json needs a 1.0.5 section (RoadmapTest). If saved-icon drawing changes, bump SavedIcons.FORMAT so old saved icons redraw.
- Before removing or renaming anything, grep the tests for stale expectations and fix them in the same push.
- New user-facing strings need Korean and Chinese translations in the same push. No raw hex colours in screen code.
- Local build/test: skip the full suite; related tests only if cheap. CI verifies. Push directly to liquid-floating-rail, no PR.
- Read ~/workspace/shared-memory/MEMORY.md before work and update it directly before finishing.
- After pushing, fetch and reset --hard FETCH_HEAD so the tree is clean, and include `git status --porcelain` being empty in the report.
