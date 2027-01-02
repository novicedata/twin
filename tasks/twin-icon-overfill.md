---
id: twin-icon-overfill
status: done
created: 2026-12-27
branch: liquid-floating-rail
---
# Twin non-substituted icons over-enlarged; Camera not substituted

## Problem (owner's words, 2026-12-27)

Apps substituted with iOS 27 artwork are fine, but apps that are not substituted get their icon image enlarged far too much. Find the cause and fix it. Also find why the Camera app is not substituted with the iOS 27 artwork and shows the Galaxy stock camera icon instead.

Owner captures (look at them first):
- ~/workspace/user/files/30882_1_7wev.jpg
- ~/workspace/user/files/30880_2_ko8b.jpg

Visible in them: KakaoPay's P and Muse's m are enlarged until cropped by the tile; Netflix's N and Toss are cropped too. Substituted apps (Instagram, YouTube, Notes, Gmail, App Store) look right. Camera shows the Galaxy stock icon, not the iOS 27 camera.

## Goal

Non-substituted icons fill the tile with no empty space but are not enlarged past cropping the artwork. The Camera app wears the iOS 27 substituted artwork like the other system apps, or the report states the exact reason it cannot.

## Constraints

- Do not change the glass light's bottom shade value (.085); the owner explicitly said to leave the bottom shade alone.
- Resource budget: no per-frame work. Icon baking happens at load; keep it there. If part of the goal cannot be met inside that budget, say so in the commit message instead of quietly dropping it or shipping an expensive version.
- LauncherScreen.kt: do not edit it. Its giant capture lambda has produced ART VerifyError crashes from capture-set changes; route around it.
- Version: bump to 1.0.6. CHANGELOG [1.0.6] section with an Added heading (WhatsNewTest requires it) and a `<!-- beta N -->` tag on the line. roadmap.json needs a 1.0.6 section (RoadmapTest). If saved-icon drawing changes, bump SavedIcons.FORMAT so old saved icons redraw.
- Before removing or renaming anything, grep the tests for stale expectations and fix them in the same push.
- New user-facing strings need Korean and Chinese translations in the same push. No raw hex colours in screen code.
- Local build/test: skip the full suite; related tests only if cheap. CI verifies. Push directly to liquid-floating-rail, no PR.
- Read ~/workspace/shared-memory/MEMORY.md before work and update it directly before finishing.
- After pushing, fetch and reset --hard FETCH_HEAD so the tree is clean, and include `git status --porcelain` being empty in the report. Report the Camera cause explicitly.

## Findings in 1.0.6

The shorter axis and the diagonal each demanded enough zoom to cover the tile. Taking the larger zoom cropped the ends of wide and tall logos. The load-time fit now stops when the first edge of the logo reaches the tile outline, including the curved corners.

Galaxy Camera (`com.sec.android.app.camera`) is a starter app but has no entry in `IconSubstitution.ASSETS`. The bundled `icons27` assets and the source `macOS-27-Icons-main.zip` both lack Camera artwork. The lookup returns null and Twin loads Samsung's installed icon. Substitution requires the iOS 27 Camera image and its package mapping.
