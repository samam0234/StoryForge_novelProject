# StoryForge — Claude Code 어댑터

@../AGENTS.md
@../.agents/skills/storyforge/SKILL.md

> 이 파일은 **어댑터**입니다. 규칙 정본은 `.agents/skills/storyforge/SKILL.md`이며, 내용이 어긋나면 정본이 이깁니다.
> 이 파일만 고치지 말고, 정본 → 루트 `AGENTS.md` → 어댑터 순서로 동기화합니다.

작업을 시작하기 전에 다음 문서를 읽고 따릅니다.

1. `StoryForge_기획서_v1.2.md` — 기획 원본 (최우선)
2. `.agents/skills/storyforge/SKILL.md` — 규칙 정본
3. `AGENTS.md` — 정본 요약과 체크리스트

빠르게 확인할 핵심 원칙 (상세는 정본):

- 기획 원본의 설계 의도·워딩·파이프라인·상태 머신을 임의로 바꾸지 않습니다. 충돌하면 먼저 사용자에게 묻습니다.
- 작업과 커밋은 `feature/*`, `bugfix/*`, `experimental/*`에서만 합니다. 병합은 `--no-ff`로 합니다.
- 커밋 기록은 평소에는 작성하지 않고 필요할 때만 작성합니다. 브랜치를 임의로 만들지 않습니다.
- 검증을 통과한 작업은 요청을 기다리지 않고 커밋 → `develop` → `main` 병합 → 두 브랜치 push → CI 확인까지 합니다. 조건은 정본 "Claude Code 상시 허가"를 따릅니다.
- Angular는 FastAPI를 직접 호출하지 않습니다. 모든 요청은 Spring Boot를 거칩니다.
- README는 필요한 곳(서비스 루트, 하위 기능을 묶는 폴더, 핵심 폴더)에만 둡니다.
- 프론트를 바꾸면 `ng test`와 **`ng build`** 를 모두 확인합니다. 단위 테스트는 화면 템플릿 오류를 놓칠 수 있습니다.
- 성능 측정·수동 검증·복구 같은 보조 실행 도구는 서비스별 `scripts/` 아래에 둡니다. Python 도구는 서비스 폴더에서 `python -m scripts.<도구>`로 실행하고 루트에 래퍼를 남기지 않습니다. 자동 회귀 테스트는 표준 테스트 경로에 둡니다.
