# Twin: remove Accessibility page + Twin notification/control centers

## User decisions (2027-01-02, verbatim)

"이게 일반 아레에 있는 접근성 부분인데. 아예 접근성 부분은 없애줘. 사용환경 또한 갤럭시 시스템만 쓸거니까. 아예 폴리오의 알림센터, 제어센터 기능 삭제해. 무슨말인지 알아? 사용 기능 삭제뿐 아니라 알림센터창 제어센터창 자체도 삭제하라는거야. 기본 쓸거니까"

"동작 줄이기 투명도 중이기 이런섯도 지우라고 페이지 자체만 없애는게 아니라 접근성 페이지 내 기능도 없애라고 한번에 좀 알아들어"

The user uses the Galaxy system panels only. Screenshots:
`~/workspace/user/files/31213_0_7duz.jpg` (Accessibility page),
`~/workspace/user/files/31215_1_nktk.jpg` (settings root, v1.0.24).

## Remove — all of it, UI and feature code

1. **The Accessibility settings page itself** (접근성 row on the settings
   root and the whole page), **and every feature on it**:
   - 사용 환경 (experience profile) selection: Twin / Android 스타일 /
     간편 (simple mode) — the profile concept goes; Galaxy system
     notification panel and quick settings are the panels, Dynamic
     Island off. Exception: swipe-down search (see Keep working).
   - 동작 줄이기 (reduce motion) — feature and every place that reads it.
   - 투명도 줄이기 (reduce transparency) — feature and every place that
     reads it, including glass settings being hidden while it was on.
   - 큰 버튼 (big buttons) and anything else on that page below the fold.
2. **Twin's notification center**: the feature and the window/panel
   itself. Swipe-down and every other entry point must land on the
   Galaxy system notification panel, not a Twin surface.
3. **Twin's control center**: the feature and the window/panel itself,
   including its settings, layout editor, tiles and gestures that opened
   it.
4. **Dynamic Island**: it was part of the Twin profile and is off in
   Android 스타일; with the profile gone and Galaxy panels only, remove
   it too unless something kept genuinely depends on it — if so, say
   what in the commit message.

## Keep working

- **Swipe-down search must survive.** User note (2027-01-02): "주의할
  점이 우리가 만든 위에서 아래로 슬라이드해서 검색 나오는게 접근성
  사용환경에서 twin으로 해야 나오고 시스템 기본으로 하면 안나오고
  알림센터가 나와" — today the swipe-down Spotlight only appears in the
  Twin profile; in Android 스타일 the same gesture opens the system
  notification panel instead. After this removal there is no profile,
  so the swipe-down gesture on Home must open Spotlight search (the
  capsule drop), NOT the Galaxy notification panel, while Twin's own
  notification/control center windows are gone. Do not simply fix
  behaviour to Android 스타일 as-is; that would kill swipe-down search.
  The Galaxy panels remain reachable the system way (status bar swipe).
- Spotlight (search capsule), home screen, dock/sidebar, folders,
  library, widgets, badges, settings pages other than Accessibility.
- Notification access / accessibility service plumbing only insofar as
  kept features still need it (e.g. badges, gestures that remain). If a
  permission or service becomes unused, remove it and say so.
- Existing user settings/backup compatibility: removing keys must not
  crash restore of an older backup.

## Constraints

- Removal means code too: implementation, settings keys, strings (all
  locales), search-index entries, and tests pinning the removed
  surfaces — grep code and tests for each removed name/label/identifier
  and fix stale expectations in the same push. Compiling is not the
  check.
- `LauncherScreen.kt`: avoid touching it; if a removal forces a change
  there, keep it minimal and say so in the commit message (giant capture
  lambda — VerifyError risk CI cannot catch).
- Resource budget: this is a removal; frame/battery cost should only
  drop. State that in the commit message.
- Version bump to 1.0.25 with CHANGELOG Added entry (bold title across
  en/ko/zh totalling at most 40 characters, `<!-- beta 0 -->` tag) and a
  roadmap.json section for 1.0.25 if roadmap.json remains.
- No local build/test; verification is CI. Push directly to
  `liquid-floating-rail`, no PR. After pushing, fetch and
  `git reset --hard FETCH_HEAD` so the tree is clean, and report
  `git status --porcelain` empty.
- Read `~/workspace/shared-memory/MEMORY.md` before starting and update
  it directly before finishing with this decision.
