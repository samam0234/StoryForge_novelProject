from app.models.schemas import ChapterContext
from app.services.chapter_generator import needs_expansion, revise_span
from app.services.continuity_checker import rule_checks
from app.core.llm import MockLLM


def _ctx() -> ChapterContext:
    return ChapterContext.model_validate({
        "project": {"title": "등대"},
        "bible": {"worldSetting": "등대는 안개 속에서만 불이 켜진다.", "characters": [{"name": "한서윤", "description": "등대지기"}]},
        "chapterNumber": 2,
        "outlineChapter": {"order": 2, "title": "등대", "beats": ["등대를 확인한다"], "characters": ["한서윤"],
                           "continuityPoints": []},
        "previousChapters": [{"number": 1, "summary": "한서윤이 등대로 향했다", "endingExcerpt": "문을 열고 안을 들여다보았다"}],
        "storyOutline": [{"order": 1, "title": "출발", "continuityPoints": ["등대의 불은 아직 꺼져 있다"]}],
        "openThreads": ["1장: 등대의 불은 아직 꺼져 있다"],
        "activeNames": ["한서윤"],
        "relatedSettings": ["등대는 안개 속에서만 불이 켜진다."],
    })


def test_short_chapter_needs_expansion_and_context_fields_round_trip():
    ctx = _ctx()
    assert needs_expansion("짧은 초안")
    assert not needs_expansion("가" * 4000)
    assert ctx.open_threads == ["1장: 등대의 불은 아직 꺼져 있다"]
    assert ctx.active_names == ["한서윤"]


def test_bridge_issue_points_at_the_opening_sentence():
    content = "한서윤은 갑자기 몇 년 뒤 사막에서 눈을 떴다. " + "가" * 4000
    issues = rule_checks(_ctx(), content)
    bridge = next(issue for issue in issues if "인과가 끊겨" in issue.description)
    assert bridge.evidence is not None and bridge.evidence in content


def test_mock_revision_returns_only_the_suggestion():
    import asyncio
    replacement = asyncio.run(revise_span(MockLLM(), "그는 아침에 떠났다.", "아침에 떠났다", "저녁에 돌아왔다"))
    assert replacement == "저녁에 돌아왔다"
