"""Story Bible 초기 생성 (기획서 §6.1)"""
# 연결: AiTaskOrchestrator.generate_bible → 이 파일 → CharacterBank(이름), prompts/bible.j2, LLMClient.structured
from app.core.llm import LLMClient
from app.models.schemas import BibleGenerateRequest, BibleGenerateResponse
from app.prompts.orchestration import render
from app.services import mock_writer


# 쓰지 않은 이름 4개와 피해야 할 비슷한 인물을 프롬프트에 넣어 Bible 초안을 만듭니다.
async def generate_bible(llm: LLMClient, request: BibleGenerateRequest) -> BibleGenerateResponse:
    if llm.is_mock:
        return mock_writer.bible(request.project, request.prompt)
    from app.services.character_bank import CharacterBank

    bank = CharacterBank()
    assigned = bank.reserve(4)
    avoid = bank.similar_notes(request.prompt)
    result = await llm.structured(
        system=render("system"),
        prompt=render(
            "bible",
            project=request.project,
            prompt=request.prompt,
            assigned_names=assigned,
            avoid_notes=avoid,
        ),
        schema=BibleGenerateResponse,
        model=request.project.model,
    )
    # 모델이 배정하지 않은 이름이나 이미 쓴 이름을 쓰면 남은 배정 이름으로 바꿉니다.
    allowed = {row["name"] for row in assigned}
    used = {row["name"] for row in bank.used()}
    spare = [row["name"] for row in assigned]
    for character in result.characters:
        if character.name in used or character.name not in allowed:
            replacement = next((name for name in spare if name not in {c.name for c in result.characters}), None)
            if replacement:
                character.name = replacement
    # 사용한 이름을 기록해 다음 작품에서 다시 쓰지 않게 합니다.
    bank.commit(result.characters, request.project.title)
    return result
