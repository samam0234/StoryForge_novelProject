"""챕터 본문·요약·이어쓰기 작업. 실행 순서는 services.orchestration이 관리합니다."""
# 연결: AiTaskOrchestrator → 이 파일 → prompts/chapter*.j2, complete.j2, summary.j2 → LLMClient
from collections.abc import AsyncGenerator
from contextlib import aclosing

from app.core.config import get_settings
from app.core.llm import LLMClient, LLMError
from app.models.schemas import ChapterContext
from app.models.orchestration import chapter_prompt_context
from app.prompts.orchestration import render
from app.services import mock_writer


# 게시본 이어쓰기 제안. 프로젝트 모델이 아니라 서버 기본 모델을 씁니다.
async def complete_text(llm: LLMClient, before: str, after: str, tone: str | None) -> str:
    if llm.is_mock:
        return mock_writer.complete(before)
    text = await llm.text(
        system=render("system"),
        prompt=render("complete", before=before, after=after, tone=tone or ""),
        max_tokens=600,
        model=None,
    )
    return text.strip()


def needs_expansion(content: str) -> bool:
    """4,000자 미만이면 같은 사건을 보강합니다. 새 사건을 더하지 않습니다."""
    return len(content.strip()) < 4000


# 본문 생성의 시작점. mock이면 mock_writer, 사건이 3개 이상이면 두 구간으로 나눠, 아니면 한 번에 씁니다.
# 실제 모델의 결과가 짧으면 _expand_short가 이어서 보강합니다.
def stream_body(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    if llm.is_mock:
        return mock_writer.stream_text(mock_writer.chapter_text(ctx), get_settings().mock_stream_delay)
    source = stream_scenes(llm, ctx) if len(ctx.outline_chapter.beats) >= 3 else _stream_whole(llm, ctx)
    return _expand_short(llm, ctx, source)


# 챕터 전체를 한 번의 요청으로 씁니다.
async def _stream_whole(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    async with aclosing(llm.stream(
        system=render("system"),
        prompt=render("chapter", **chapter_prompt_context(ctx)),
        model=ctx.project.model,
    )) as stream:
        async for chunk in stream:
            yield chunk


# 본문을 그대로 흘려보낸 뒤, 4,000자보다 짧으면 이미 쓴 글을 넘겨 한 번 더 이어 씁니다.
async def _expand_short(llm: LLMClient, ctx: ChapterContext, source: AsyncGenerator[str, None]) -> AsyncGenerator[str, None]:
    parts: list[str] = []
    async with aclosing(source) as stream:
        async for chunk in stream:
            parts.append(chunk)
            yield chunk
    written = "".join(parts).strip()
    if not needs_expansion(written):
        return
    yield "\n\n"
    prompt = render("chapter_expand", **chapter_prompt_context(ctx), written=written)
    async with aclosing(llm.stream(system=render("system"), prompt=prompt, model=ctx.project.model)) as stream:
        async for chunk in stream:
            yield chunk


async def revise_span(llm: LLMClient, content: str, evidence: str, suggestion: str) -> str:
    """인용 구간을 대체할 문장만 받습니다. 원고 전체를 다시 쓰지 않습니다."""
    if evidence not in content:
        raise LLMError("본문에서 그 인용 구간을 찾지 못했습니다.")
    if llm.is_mock:
        return suggestion.strip()
    text = (await llm.text(
        system=render("system"),
        prompt=render("chapter_revise", evidence=evidence, suggestion=suggestion),
        max_tokens=800,
        model=None,
    )).strip()
    # 인용 구간보다 지나치게 긴 답은 전체를 다시 쓴 것으로 보고 거절합니다.
    if not text or len(text) > max(800, len(evidence) * 4):
        raise LLMError("구간 수정이 한 구간을 벗어났습니다.")
    return text


# 사건을 앞뒤 절반으로 나눠 차례로 씁니다. 뒤 구간에는 실제로 쓴 앞 본문을 넘겨 자연스럽게 잇습니다.
async def stream_scenes(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    beats = ctx.outline_chapter.beats
    middle = (len(beats) + 1) // 2
    written: list[str] = []
    for index, scene_beats in enumerate((beats[:middle], beats[middle:])):
        if index:
            written.append("\n\n")
            yield "\n\n"
        prompt = render("chapter_scenes", **chapter_prompt_context(ctx),
                        # 목표 분량은 앞 구간 3,200자, 뒤 구간은 전체 5,600자에서 남은 만큼(최소 1,600자)입니다.
                        scene_beats=scene_beats, scene_number=index + 1, written="".join(written),
                        target_chars=max(1600, 5600 - sum(map(len, written))) if index else 3200)
        async with aclosing(llm.stream(system=render("system"), prompt=prompt, model=ctx.project.model)) as stream:
            async for chunk in stream:
                written.append(chunk)
                yield chunk


# 지금은 mock 흐름에서만 부릅니다. 실제 모델의 요약은 chapter_analysis가 검증과 함께 만듭니다.
async def summarize(llm: LLMClient, ctx: ChapterContext, content: str) -> str:
    """다음 챕터 컨텍스트로 쓰일 요약"""
    if llm.is_mock:
        return mock_writer.summary(ctx)
    text = await llm.text(
        system=render("system"), prompt=render("summary", content=content), max_tokens=2000, model=ctx.project.model
    )
    return text.strip()
