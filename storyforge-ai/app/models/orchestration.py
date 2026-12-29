"""챕터 작업의 스트림 이벤트와 필수 프롬프트 컨텍스트 계약을 한곳에서 정의합니다."""
# 연결: AiTaskOrchestrator가 Token·Done을 만들고 api/v1/chapter.py가 SSE로 바꿉니다.
from dataclasses import dataclass

from app.models.schemas import ChapterContext, ChapterGenerateResult
from app.services.story_scout import lines as pioneering_lines


# 본문 조각 하나 → SSE token
@dataclass
class Token:
    text: str


# 제목·본문·요약·검증 결과가 담긴 최종 결과 → SSE done
@dataclass
class Done:
    result: ChapterGenerateResult


# 챕터 생성·보강·공동 분석·검증 템플릿이 함께 쓰는 값. 키 이름은 prompts/*.j2의 변수와 같아야 합니다.
def chapter_prompt_context(context: ChapterContext) -> dict[str, object]:
    """Bible·Outline·이전 요약·인물 상태를 자르거나 수정하지 않고 전달합니다."""
    return {
        "project": context.project,
        "bible": context.bible,
        "chapter_number": context.chapter_number,
        "previous_chapters": context.previous_chapters,
        "outline": context.outline_chapter,
        "story_outline": context.story_outline,
        # 직전 장면과 이번 사건을 잇는 문장 제안 ← story_scout.lines
        "pioneering": pioneering_lines(context),
        "open_threads": context.open_threads,
        "active_names": context.active_names,
        "related_settings": context.related_settings,
    }
