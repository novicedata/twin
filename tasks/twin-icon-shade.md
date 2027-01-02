---
id: twin-icon-shade
status: done
created: 2026-12-27
branch: liquid-floating-rail
---
# Twin icon shade gradient

## Problem (owner's words, 2026-12-27)

For depth, the icon's top stays as-is and it turns grey toward the bottom — that gradient was built in before. Now it seems not to apply as a gradient: the whole icon turns grey instead. The owner installed 1.0.2 (which includes the 1.0.1 icon-fill change) and reports the whole icon reading grey.

## Goal

The depth gradient applies as designed: the top of the icon keeps its original colour, and the grey shade grows toward the bottom. The icon as a whole must not read grey. The 1.0.1 icon-fill behaviour (glyph enlarged from the centre until no empty space, then light) must keep working.

## Constraints

- Do not change the glass light's bottom shade value (.085); the owner explicitly said to leave the bottom shade alone.
- Resource budget: no per-frame work. Icon baking happens at load; keep it there. If part of the goal cannot be met inside that budget, say so in the commit message instead of quietly dropping it or shipping an expensive version.
- LauncherScreen.kt: do not edit it. Its giant capture lambda has produced ART VerifyError crashes from capture-set changes; route around it.
- Version: bump to 1.0.3. CHANGELOG [1.0.3] section with an Added heading (WhatsNewTest requires it) and a `<!-- beta N -->` tag on the line. roadmap.json needs a 1.0.3 section (RoadmapTest). If saved-icon drawing changes, bump SavedIcons.FORMAT so old saved icons redraw.
- Before removing or renaming anything, grep the tests for stale expectations and fix them in the same push.
- New user-facing strings need Korean and Chinese translations in the same push. No raw hex colours in screen code.
- Local build/test: skip the full suite; related tests only if cheap. CI verifies. Push directly to liquid-floating-rail, no PR.
- Read ~/workspace/shared-memory/MEMORY.md before work and update it directly before finishing.
- After pushing, fetch and reset --hard FETCH_HEAD so the tree is clean, and include `git status --porcelain` being empty in the report.
