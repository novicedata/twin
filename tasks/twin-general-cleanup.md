# Twin Settings › General cleanup — keep only what the user checked

## User decisions (2027-01-01, verbatim)

"하나하나 이제 없앨거 없애자. 우선은 twin의 앱 내 일반 페이지 누르면 나오는 항목 들이야. 각 항목들의 내부 항목 까지 모두 정리해서 뭐뭐 있는지 만들어줘 체크리스트 형태로. 내가 남길거만 체크 할테니 나머지는 보이는 부분 + 해당 기능까지 전부 없앨거야. 항목 확인이랑 체크리스트 만드는건 히메가. 삭제 파트는 코덱스 extra high 맡길거야."

"체크 했고 여기에서 10은 지금 내가 사용하는 권한 부분만 남겨줘"

The user checked keep-items on a checklist covering every row of the
General page and its sub-pages. Everything not checked below is to be
removed: the visible UI **and** the underlying feature/code, not just
hidden. Where a removed feature is shared with surfaces outside General
(e.g. update checking also drives the in-app update prompt), keep only
what the kept items need and remove the rest; if a kept item depends on
part of a removed feature, keep that part and say so in the commit
message.

## Keep (checked by the user)

### 1. 소프트웨어 업데이트 (Software Update page)
- 버전·업데이트 상태 카드 (version / update status card)
- 업데이트 카드 (update card: new version, release notes, download,
  update now / tonight)
- 업데이트 확인 행 (manual update check row)

### 5. 백업 (Backup page)
- 백업 저장… (save backup to Download/Twin JSON)
- 파일에 백업 저장… (save backup to file)
- 백업에서 복원… (restore from backup, incl. restore review dialog)
- 저장·복원 결과 알림 (save/restore result alerts)

### 6. 고급 (Advanced page)
- 오류 보고서 카드 (crash reports card)
- 성능 기록 카드 (performance recording card)

### 7. 도움말 (Help page)
- 버그 신고 (report a bug: email/GitHub, screenshot attach)

### 10. 개인정보 보호 및 권한 (Privacy & Permissions page)
- Keep only the permission rows for permissions the user currently uses
  ("지금 내가 사용하는 권한 부분만 남겨줘"). Determine from the code and
  the app's active features which of these rows correspond to permissions
  actually in use (홈 앱, 알림 접근, 제스처 서비스/접근성, 방해 금지
  접근, 시스템 설정 변경, 사용 정보 접근, 연락처, 디지털 어시스턴트),
  keep those rows, and remove the rest with their features. State in the
  commit message which rows were kept and the evidence for each. If a
  permission's use cannot be determined from code, keep the row and say
  so rather than removing a permission the user may rely on.

## Remove (everything else on the General page and its sub-pages)

- 1. 소프트웨어 업데이트: 후원자 행, 자동 업데이트 선택, 베타 업데이트
  선택, 베타 티저, 이전 버전 보기·롤백, 하단 검증 안내.
  (Manual check + update card stay; automatic/beta/rollback machinery
  goes. If the kept update card needs the download/install path, keep
  that path.)
- 2. 팁: whole Tips page and its General row.
- 3. 언어: language row.
- 4. 저장공간: whole Storage page and its General row.
- 5. 백업: 레이아웃 기록 카드 (layout history snapshots), 선택기 대기
  다이얼로그.
- 6. 고급: 스크린샷 모드 + 앱 바꾸기 하위 페이지, 녹화 중 비공개,
  안전 모드 카드, 시스템 브리지 하위 페이지, 기능 권한 카드,
  최근 활동 카드, Developer 하위 페이지.
  (Advanced page itself stays with only 오류 보고서 + 성능 기록.)
- 7. 도움말: 기능 제안, 번역 돕기, 테스트할 항목 하위 페이지,
  알려진 문제, 릴리스 노트, 시작 안내 다시 보기, 도움말 팁 영역.
  (Help page itself stays with only 버그 신고.)
- 8. 개발 계획: whole Roadmap page and its General row. Note: roadmap.json
  is also read by tests (RoadmapTest) and the release flow — remove the
  page and its readers consistently; if the data file must stay for the
  release process, say so in the commit message.
- 9. 크레딧: whole Credits page and its General row.
- 10. 개인정보 보호 및 권한: 상단 안내 노트, 금융 앱 접근성 경고 노트,
  and permission rows not currently used (see Keep section).
- 11. Twin 후원: whole Support page, 후원자 하위 페이지, 후원자 명단
  하위 페이지, and the General row. This includes supporter code /
  beta-access machinery insofar as nothing kept needs it.

General page rows for fully removed sections (팁, 언어, 저장공간,
개발 계획, 크레딧, Twin 후원) go too. Remaining General rows:
소프트웨어 업데이트, 백업, 고급, 도움말, 개인정보 보호 및 권한.

## Constraints

- Removal means code too: delete the feature's implementation, settings
  keys, strings (all locales), search-index entries, and tests that pin
  the removed surface — grep code and tests for each removed name/label/
  identifier and fix stale expectations in the same push. Compiling is
  not the check.
- Do not break kept features that share code with removed ones (update
  download/install, backup/restore, crash reports, performance
  recording, bug report, in-use permissions). State any shared part kept
  for a kept feature in the commit message.
- `LauncherScreen.kt`: avoid touching it; if a removal forces a change
  there, keep it minimal and say so in the commit message (giant capture
  lambda — VerifyError risk CI cannot catch).
- Resource budget: this is a removal; frame/battery cost should only
  drop. State that in the commit message.
- Version bump to 1.0.24 with CHANGELOG Added entry (bold title across
  en/ko/zh totalling at most 40 characters, `<!-- beta 0 -->` tag) and a
  roadmap.json section for 1.0.24 if roadmap.json remains.
- No local build/test; verification is CI. Push directly to
  `liquid-floating-rail`, no PR. After pushing, fetch and
  `git reset --hard FETCH_HEAD` so the tree is clean, and report
  `git status --porcelain` empty.
- Read `~/workspace/shared-memory/MEMORY.md` before starting and update it
  directly before finishing with the keep/remove decision.
