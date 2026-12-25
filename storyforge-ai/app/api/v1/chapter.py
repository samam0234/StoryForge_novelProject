"""챕터 생성 SSE. 이벤트: token(본문 조각) → done(ChapterGenerateResult JSON) | error(메시지)"""
# 연결: Spring Boot AiServiceClient → 이 파일(/internal/generate/*) → AiTaskOrchestrator
# - /chapter 본문 생성(SSE), /review 수정본 재검증, /revise 인용 구간 수정, /complete 게시본 이어쓰기
import logging
from collections.abc import AsyncIterator
from contextlib import aclosing

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse

from app.core.llm import LLMError
from app.api.dependencies import get_tasks
from app.services.orchestration import AiTaskOrchestrator
from app.models.schemas import (
    ChapterContext, ChapterReviewRequest, ChapterReviewResult, CompleteRequest, CompleteResponse,
    SpanReviseRequest, SpanReviseResponse,
)
from app.models.orchestration import Done, Token

router = APIRouter()
log = logging.getLogger(__name__)


# 이벤트 하나를 SSE 형식의 글자로 만듭니다.
def sse(event: str, data: str) -> str:
    # 여러 줄 데이터는 줄마다 data: 를 붙입니다 (수신 측에서 \n으로 다시 합칩니다).
    lines = "\n".join(f"data: {line}" for line in data.split("\n"))
    return f"event: {event}\n{lines}\n\n"


# 게시본 편집기의 이어쓰기 제안 ← WorkService.complete. 저장하지 않습니다.
@router.post("/complete", response_model=CompleteResponse, response_model_by_alias=True)
async def complete(request: CompleteRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> CompleteResponse:
    suggestion = await tasks.complete(request.before, request.after, request.tone)
    return CompleteResponse(suggestion=suggestion)


# 사람이 고친 원고를 승인하기 전에 다시 요약·검증합니다 ← PipelineOrchestrator.confirmChapter
@router.post("/review", response_model=ChapterReviewResult, response_model_by_alias=True)
async def review(request: ChapterReviewRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> ChapterReviewResult:
    return await tasks.review_chapter(request)


# 연속성 이슈의 인용 구간을 대신할 문장만 돌려줍니다 ← PipelineOrchestrator.reviseSpan
@router.post("/revise", response_model=SpanReviseResponse, response_model_by_alias=True)
async def revise(request: SpanReviseRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> SpanReviseResponse:
    try:
        replacement = await tasks.revise_span(request)
    except LLMError as exc:
        log.warning("span revision rejected: %s", exc)
        raise
    return SpanReviseResponse(replacement=replacement)


# 챕터 생성 ← PipelineOrchestrator.generateChapter. 본문은 token으로 흘리고, 요약과 검증까지 끝나면 done을 보냅니다.
@router.post("/chapter")
async def chapter(ctx: ChapterContext, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> StreamingResponse:
    async def events() -> AsyncIterator[str]:
        try:
            # 받는 쪽이 연결을 끊으면 모델 스트림까지 바로 닫아 추론 자리를 돌려줍니다.
            async with aclosing(tasks.generate_chapter(ctx)) as generation:
                async for item in generation:
                    if isinstance(item, Token):
                        yield sse("token", item.text)
                    elif isinstance(item, Done):
                        yield sse("done", item.result.model_dump_json(by_alias=True))
        # 응답이 이미 시작돼 상태 코드를 바꿀 수 없으므로 실패를 error 이벤트로 알립니다.
        except LLMError as e:
            log.warning("chapter generation failed: %s", e)
            yield sse("error", str(e))
        except Exception:
            log.exception("unexpected chapter generation error")
            yield sse("error", "AI 서비스 내부 오류")

    return StreamingResponse(events(), media_type="text/event-stream", headers={"Cache-Control": "no-cache"})
