# docs/vaildates/

배포·데모 전에 사람이 손으로 확인하는 **수동 검증 체크리스트** 폴더입니다.

> **폴더명 스펠링(`vaildates`)은 의도적입니다. 교정하지 않습니다.**

## 파일명

`대상-목적.md` (kebab-case). 예: `mvp-demo.md`, `chapter-pipeline-release.md`

## 템플릿

```markdown
# 체크리스트 제목

- 대상 버전 / 커밋:
- 확인자:
- 일시:

## 사전 조건
- [ ] 서비스 기동 확인 (포트는 ../plan/CURRENT_STACK.md)

## 파이프라인
- [ ] Story Bible 생성 → 편집 → 확정 (BIBLE_DRAFT → BIBLE_CONFIRMED)
- [ ] Outline 생성 → 편집 → 확정 (OUTLINE_DRAFT → OUTLINE_CONFIRMED)
- [ ] 챕터 생성 스트리밍 시작 (목표: 5초 이내)
- [ ] Continuity 리포트 표시
- [ ] CHAPTER_REVIEW 단계에서 승인 / 재생성 동작

## 보안·경계
- [ ] 브라우저에서 FastAPI에 직접 접근할 수 없음
- [ ] `.env` 시크릿이 저장소에 없음

## 결과
- 통과 / 실패 항목과 후속 조치
```

위 항목은 기획서 §4, §6, §7, §13을 기준으로 한 예시입니다. 대상에 맞게 고쳐 씁니다.

## 문서 목록

| 문서 | 대상 | 최근 확인일 |
|------|------|-------------|
| [local-check-2026-12-30.md](local-check-2026-12-30.md) | Gmail 실제 발송·수신, 내보내기 API의 EPUB 검사, 전체 테스트 | 2026-12-30 |
| [local-check-2026-12-27.md](local-check-2026-12-27.md) | epubcheck 검사, 장면 구분선 | 2026-12-27 |
| [local-check-2026-12-22.md](local-check-2026-12-22.md) | SMTP 인증, EPUB 구조, Gemma 3장 반복 | 2026-12-22 |
| [local-check-2026-12-08.md](local-check-2026-12-08.md) | 화면 38건, 인용 표시, 콘솔 기각, Word로 RTF·DOCX·ODT, Gemma 한 장 | 2026-12-08 |
| [browser-check-2026-11-15.md](browser-check-2026-11-15.md) | 수동 브라우저 점검 34건과 확인하지 않은 범위 | 2026-11-15 |
| [docs-overhaul-2026-11-15.md](docs-overhaul-2026-11-15.md) | 문서 개편 전 자동 검사 전체와 발견 사항 | 2026-11-15 |
| [community-release.md](community-release.md) | 커뮤니티 공개 배포 전 | 아직 수행 전 |
| [operations-console-release.md](operations-console-release.md) | 콘솔·운영 API·Ollama | 2026-11-10, 브라우저 미검증 |
| [local-followup.md](local-followup.md) | SMTP·다중 챕터·긴 입력·회복 | 2026-11-10, 브라우저 미검증·최신 통합 명령 기록 |
| [diagnostics-integration.md](diagnostics-integration.md) | 코드 진단·이전 전체 검사·AI 실행 계층 64건·통합 범위 | 2026-11-10, 커밋·병합·푸시 직접 명령 |
