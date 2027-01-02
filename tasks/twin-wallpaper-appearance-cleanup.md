# Twin: 배경화면 및 외관 page cleanup + blurred-wallpaper download

## User request (2027-01-03, verbatim)

"배경화면 및 외관 페이지야.

1. 배경화면 복제본 파트의 설명들이 너무 길어. 최소 설명만 남기거나 아예 삭제할 부분 삭제해.

2. 배경화면 복제본(블러 버전) 다운 버튼 만들어줘. 그럼 각 커버, 가로, 세로 화면 홈화면 흐리게 버전일때 사진 갤러리에 다운되게

3. 테마 기능 없애줘 지금 적용되는게 기본 같은데 기본만 남기면대

4. 외관 부분 없애줘. 아마 앱 디자인 말하는거같은데 다크모드에서 배경화면 어둡게 기능도 어처피 지금 안되는거 같은데 없애줘.

5. 강조색상도 고르는거 없애줘 지금거만 남겨

6. 홈화면 텍스트에서는 상태링 고르는거만 남기고 삭제.

7. 글래스도 저 수치대로 고정값 남기고 스와이프로 수정하는 기능 없애줘

8. 둥근 모서리 기능도 없애줘.

전체적으로 없애달라는 건 기능 자체(코드)와 선택지 및 설정에 보이는 표시들 까지 삭제하라는거야. 단, 지금 적용되고 있는게 있으면 그건 삭제가 아니라 값 남겨야하고

코덱스 엑스트라하이시켜"

Screenshots (current state, v1.0.25):
`~/workspace/user/files/31218_2_hjrc.jpg`, `31220_3_3ewa.jpg`,
`31222_4_mifm.jpg`, `31224_5_5vnp.jpg`.

## What to do, item by item

General rule from the user: "remove" means the feature code, the choices,
and the settings UI all go. Where something is currently applied, the
applied value stays as a fixed value — only the ability to change it goes.

1. **Wallpaper replica section**: the explanatory texts are too long.
   Trim to the minimum needed or delete outright. Keep the toggles and
   per-screen photo pickers working as they do now.
2. **New: download button for the blurred wallpaper replica.** One button
   (placement in that section, your call) that saves the blurred
   ("홈 배경화면 흐리게") version of each screen's wallpaper — cover,
   inner portrait (세로), inner landscape (가로) — to the photo gallery
   (MediaStore, so they appear in the gallery app). Use the same baked
   blurred image the launcher already renders from, at its stored
   resolution; do not re-blur differently. If a screen follows the system
   wallpaper and no replica exists for it, still save what the blurred
   home background would be for that screen, or skip it with a clear
   result message — pick the behaviour that never saves a wrong image,
   and say which you chose in the commit message. Report success/failure
   to the user in-app.
3. **Theme**: remove the theme feature. Currently applied is "Classic"
   (the default) — that look stays, fixed.
4. **Appearance (외관)**: remove the whole section — 밝게/어둡게/시스템
   설정 따르기/일몰부터 일출까지 and 다크 모드에서 배경화면 어둡게.
   Currently checked is 밝게; keep the app looking exactly as it does now
   for the user (settings screens are dark in the screenshots — do not
   change the current rendered look, just remove the choice and the
   dark-mode wallpaper dimming feature).
5. **Accent colour (강조 색상)**: remove the picker; Twin 청록색 (teal,
   currently checked) stays fixed.
6. **Home screen text (홈 화면 텍스트)**: keep ONLY the 상태 링 색상
   (status ring colour) picker, currently 어둡게. Remove 텍스트 색상
   (currently 자동) and its explanation; the automatic behaviour stays
   fixed as it renders now.
7. **Glass (글래스)**: fix the current values and remove the sliders and
   the 스타일 picker: 위젯 26%, 사이드바 33%, 윤곽선 16%, 배경화면 색조
   50%. These exact numbers become constants.
8. **Rounded corners (둥근 모서리)**: remove the feature (currently off).

## Constraints

- Removal = code, settings keys, strings (all locales), search-index
  entries, and tests pinning removed surfaces — grep code and tests for
  each removed name/label/identifier, fix stale expectations in the same
  push. Old backups containing removed keys must still restore without
  crashing.
- Fixed values must render identically to now; do not retune.
- `LauncherScreen.kt`: avoid touching; if forced, minimal and noted in
  the commit message (VerifyError risk CI cannot catch).
- Resource budget: removals should only reduce frame/battery cost; the
  download button does work only when tapped. State this in the commit
  message.
- Version bump to 1.0.26, CHANGELOG Added entry (bold title across
  en/ko/zh at most 40 characters total, `<!-- beta 0 -->` tag),
  roadmap.json section if it remains. New strings in Korean + Chinese
  together, no raw hex colours.
- No local build/test; verification is CI. Push directly to
  `liquid-floating-rail`, no PR. After pushing, fetch and
  `git reset --hard FETCH_HEAD`; report `git status --porcelain` empty.
- Read `~/workspace/shared-memory/MEMORY.md` before starting and update
  it directly before finishing with this decision.
