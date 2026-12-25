"""본문 한 번의 입력으로 요약과 연속성 판단을 함께 수행합니다."""
# 연결: AiTaskOrchestrator(생성 직후, 수정본 검증) → analyze → prompts/chapter_analysis.j2. 규칙 검사와 점수는 continuity_checker가 맡습니다.
from app.core.llm import LLMClient
from app.core.ollama import LLMError
from app.models.orchestration import chapter_prompt_context
from app.models.schemas import ChapterAnalysis, ChapterContext, ChapterReviewResult, ContinuityResult
from app.prompts.orchestration import render
from app.services.continuity_checker import rule_checks, score, verified_evidence


# 요약이 비면 실패로 처리합니다. 다음 챕터가 요약을 컨텍스트로 쓰기 때문입니다.
async def analyze(llm: LLMClient, context: ChapterContext, content: str) -> ChapterReviewResult:
    result = await llm.structured(
        system=render("system"),
        prompt=render("chapter_analysis", **chapter_prompt_context(context), content=content),
        schema=ChapterAnalysis,
        model=context.project.model,
    )
    summary = result.summary.strip()
    if not summary:
        raise LLMError("챕터 요약이 비어 있어 생성 결과를 완료할 수 없습니다.")
    # 규칙 검사 결과에 모델이 찾은 이슈를 더합니다. 어느 쪽도 빼지 않습니다.
    issues = rule_checks(context, content) + verified_evidence(result.issues, content)
    return ChapterReviewResult(summary=summary, report=ContinuityResult(issues=issues, score=score(issues)))
