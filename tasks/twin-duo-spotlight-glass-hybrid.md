# Twin Duo Spotlight capsule glass — hybrid implementation

## User decisions

- 2027-01-01: "이게 진짜 듀오 검색 알약 내려오는건데 저 그래픽 효과를 최대한 똑같이 구현하려면 어떻게 할까. 실시간 글래스 적용하면 너무 버벅일까봐. 방안 한번 생각해달라해줘 코덱스 울트라"
- After the ideas report, the user picked: "④번 하이브리드 방식으로 코덱스 울트라 시켜줘"

Reference video (real iPhone Duo Spotlight drop, user's recording):
`~/workspace/user/media_library/video/34/3458d35db99d76afa6e3b26250a8226e10eac2ae937f77e7a8b729dadd2b6609.mp4`

## Approved approach (from the ideas report, apply as written)

Real-time glass over the whole capsule is not used. Keep the existing
single baked glass image, and during the descent control the black
density, the region that turns transparent, and the edge light separately.

Findings from the Duo video that this must reproduce:

1. The black lifts from the bottom up. The very bottom opens first and
   the transparent region widens upward; even after landing, the top
   stays nearly pure black and only the lower part settles as glass.
2. Refraction is strong: background widget text bends along the curved
   surface and appears stretched/flipped near the bottom. Strong blur
   would erase this.
3. A thin bright edge light lives at the bottom only; the top blends
   into black with almost no white rim.
4. Sequence: solid black droplet → search text and cursor faintly appear
   → real home background starts showing from the very bottom → bottom
   rim and baked refraction sharpen gradually → glass density and light
   complete smoothly around landing. Brightness at 90% height in the
   video: 34 at 0.700s, 64 at 0.750s, ~90 at 0.800s, ~110 settled
   (white widget = 255). Settled brightness by height: 40% → 0,
   50% → 6, 60% → 23, 75% → 60, 90% → 110, 95% → ~135.

Starting black-opacity gradient proposed in the report (adjust against
the actual composite result):

| Capsule height | Black opacity |
|---|---|
| 0–40% | 100% |
| 50% | 98% |
| 60% | 91% |
| 75% | 76% |
| 90% | 57% |
| 95% | 47% |
| 100% | 35–40% |

Finish the last few pixels with a separate bright rim.

Refraction: keep the existing 1.2dp blur or compare slightly lower;
concentrate refraction at the bottom and both ends; add the curved-surface
effect where background pattern compresses and partly flips near the
bottom; emphasise the thin bright line at the bottom only; keep these
values capsule-only so dock and folder glass are unaffected.

Performance guards:

- One glass capture when search opens, as now.
- No extra blur and no full real-time refraction during the animation.
- The drop animation continues even if the capture is late; if the glass
  is late, keep the gradient and blend in naturally.
- Typing, cursor blink and keyboard movement must not re-capture the glass.

## Constraints

- The drop animation itself must not change: droplet shape, path, width/
  height growth, spring, rebound, cover offset — exactly as in 1.0.22.
  Only the capsule material (black density, transparent region, edge
  light, baked glass blend) may change.
- The grey results panel (position, colour, blur, opacity) stays untouched.
- `LauncherScreen.kt` stays untouched.
- Resource budget: state frame/battery/heat cost in the commit message.
  If the look cannot be matched within budget, say so there instead of
  silently shipping a more expensive version.
- Update every test that pins the old capsule timing/look in the same push
  (grep first; `SpotlightCapsuleTest` and `HomeGlassTest` both pin it).
- Version bump to 1.0.23 with CHANGELOG Added entry (bold title across
  en/ko/zh totalling at most 40 characters, `<!-- beta 0 -->` tag) and a
  roadmap.json section for 1.0.23.
- No local build/test; verification is CI. Push directly to
  `liquid-floating-rail`, no PR. After pushing, fetch and
  `git reset --hard FETCH_HEAD` so the tree is clean, and report
  `git status --porcelain` empty.
- Read `~/workspace/shared-memory/MEMORY.md` before starting and update it
  directly before finishing with any new decision.
