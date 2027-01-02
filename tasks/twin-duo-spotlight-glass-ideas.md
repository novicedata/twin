# Duo Spotlight capsule glass — ideas only

## User request (2027-01-01, verbatim)

"이게 진짜 듀오 검색 알약 내려오는건데 저 그래픽 효과를 최대한 똑같이 구현하려면 어떻게 할까. 실시간 글래스 적용하면 너무 버벅일까봐. 방안 한번 생각해달라해줘 코덱스 울트라"

Reference video (real iPhone Duo Spotlight drop, user's recording):
`~/workspace/user/media_library/video/34/3458d35db99d76afa6e3b26250a8226e10eac2ae937f77e7a8b729dadd2b6609.mp4`

## Task — ideas only, no code changes

Study the reference video frame by frame and work out what graphic effect
the real Duo search capsule uses as it drops: how the black, the glass,
the refraction/edge light, the transparency over the home screen behind
it, and the results panel each behave over time.

Then propose how Twin could reproduce that look as closely as possible,
given the user's worry that real-time glass would stutter. Compare
approaches (for example: real-time glass, baked/pre-rendered glass,
hybrid tricks) with honest frame, battery and heat cost for each, how
close each gets to the Duo look, and what each would sacrifice. End with
a recommendation and what would need device verification.

Context: Twin's current capsule (1.0.22) drops as a black droplet that
fades to a baked glass gradient; the user has repeatedly said the drop
animation itself must not change and only the capsule's black-to-glass
look is in question. The grey results panel stays as is unless an
approach genuinely requires otherwise — say so explicitly if it does.

## Constraints

- Ideas only: do not edit code, do not commit, do not push.
- Read `~/workspace/shared-memory/MEMORY.md` before starting. Do not
  update it for an ideas-only answer unless a decision was made.
- Resource budget is a hard constraint: approaches that cost real-time
  blur/refraction per frame must state that cost plainly, not assume it
  away.
