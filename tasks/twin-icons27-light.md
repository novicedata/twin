# Twin iOS 27 라이트 아이콘 적용

## 배경

연우 지시 (2026-12-27 22:59): "그래 우선 라이트 모드만 매핑해서 적용시켜줄래"

Figma 파일 "iOS 27 App Icons • Free Resource"에서 라이트·다크·틴트 3모드 × 68개를 추출했다. 이번에는 라이트만 적용한다. 다크·틴트는 적용하지 않는다.

추출물: ~/workspace/icons27-figma/Light-01.png ~ Light-68.png (512×512 PNG)
매핑 (번호 → 이름, 눈으로 확인): ~/workspace/icons27-figma/light-mapping.txt
base64 변환본: ~/workspace/icons27-figma/light-b64/<이름>.b64

현재 Twin 에셋 (app/src/main/assets/icons27/): appstore, books, calculator, contacts, finder, findmy, games, mail, maps, messages, music, news, notes, phone, photos, reminders, safari, settings, tv, voicememos, weather (21종, macOS 27 zip 출처, 라이트)

## 목표

- Figma 라이트 아이콘 중 현재 에셋에 없는 것들을 icons27 에셋으로 추가하고, 대응되는 안드로이드 앱 패키지에 매핑한다. 특히 카메라(삼성 카메라 앱)가 iOS 27 카메라 아이콘으로 대체돼야 한다 — 지금까지 매핑·에셋이 없어 갤럭시 기본 아이콘이었다.
- 이미 있는 21종은 기존 에셋을 유지한다 (교체하지 않는다).
- 대응 앱이 없는 아이콘(예: Apple Store, TestFlight 등)은 에셋만 넣어두고 매핑은 하지 않아도 된다. 판단은 구현자 몫이다.

## 제약

- 아래 그늘 값 .085는 건드리지 않는다 (2026-12-26 연우 지시).
- 자원 제약: 자원을 너무 많이 쓰면 발열과 버벅임이 생기므로 그 거래는 받아들일 수 없다. 예산 안에서 못 맞추는 부분은 조용히 빼거나 비싼 버전을 넣지 말고 커밋 메시지에 적을 것.
- 바이너리는 base64 텍스트(.b64)로 넣는다. 아이콘 그리기 방식이 바뀌면 SavedIcons.FORMAT을 범프한다.
- CHANGELOG 항목마다 `<!-- beta N -->` 태그, 새 릴리스 섹션에 Added 제목, roadmap.json에 해당 버전 섹션 필수. 기능·화면 제거 시 테스트 grep해 낡은 기대값 같은 푸시에 수정.
- 로컬 빌드·테스트 없이 푸시, 검증은 CI. 버전은 1.0.9로 범프.
- 푸시 후 fetch + `git reset --hard FETCH_HEAD`로 트리를 원격 헤드와 일치시키고 `git status --porcelain`이 비었음을 보고에 포함한다.
- 작업 전 ~/workspace/shared-memory/MEMORY.md를 읽고, 끝나기 전에 새 결정·변경을 그 파일에 직접 갱신한다.
