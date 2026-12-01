"""챕터 본문·요약·이어쓰기 작업. 실행 순서는 services.orchestration이 관리합니다."""
from collections.abc import AsyncGenerator
from contextlib import aclosing

from app.core.config import get_settings
from app.core.llm import LLMClient, LLMError
from app.models.schemas import ChapterContext
from app.models.orchestration import chapter_prompt_context
from app.prompts.orchestration import render
from app.services import mock_writer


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


def stream_body(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    if llm.is_mock:
        return mock_writer.stream_text(mock_writer.chapter_text(ctx), get_settings().mock_stream_delay)
    source = stream_scenes(llm, ctx) if len(ctx.outline_chapter.beats) >= 3 else _stream_whole(llm, ctx)
    return _expand_short(llm, ctx, source)


async def _stream_whole(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    async with aclosing(llm.stream(
        system=render("system"),
        prompt=render("chapter", **chapter_prompt_context(ctx)),
        model=ctx.project.model,
    )) as stream:
        async for chunk in stream:
            yield chunk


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
    if not text or len(text) > max(800, len(evidence) * 4):
        raise LLMError("구간 수정이 한 구간을 벗어났습니다.")
    return text


async def stream_scenes(llm: LLMClient, ctx: ChapterContext) -> AsyncGenerator[str, None]:
    beats = ctx.outline_chapter.beats
    middle = (len(beats) + 1) // 2
    written: list[str] = []
    for index, scene_beats in enumerate((beats[:middle], beats[middle:])):
        if index:
            written.append("\n\n")
            yield "\n\n"
        prompt = render("chapter_scenes", **chapter_prompt_context(ctx),
                        scene_beats=scene_beats, scene_number=index + 1, written="".join(written),
                        target_chars=max(1600, 5600 - sum(map(len, written))) if index else 3200)
        async with aclosing(llm.stream(system=render("system"), prompt=prompt, model=ctx.project.model)) as stream:
            async for chunk in stream:
                written.append(chunk)
                yield chunk


async def summarize(llm: LLMClient, ctx: ChapterContext, content: str) -> str:
    """다음 챕터 컨텍스트로 쓰일 요약"""
    if llm.is_mock:
        return mock_writer.summary(ctx)
    text = await llm.text(
        system=render("system"), prompt=render("summary", content=content), max_tokens=2000, model=ctx.project.model
    )
    return text.strip()
