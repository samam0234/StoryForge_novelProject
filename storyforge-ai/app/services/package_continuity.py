"""패키지 전체 Continuity 검사: 묶인 작품끼리 인물, 세계 규칙, 연표가 어긋나는지 봅니다.

규칙 기반 검사는 항상 실행하고, 실제 LLM이 연결되어 있으면 LLM 검증 결과를 더합니다.
같은 이름이 같은 인물이라는 보장은 없으므로 규칙 검사는 "확인이 필요하다"까지만 알립니다.
"""
# 연결: AiTaskOrchestrator.check_package → 이 파일 → prompts/package_continuity.j2 → LLMClient.structured
from app.core.llm import LLMClient
from app.models.schemas import PackageContinuityRequest, PackageContinuityResult, PackageIssue, PackageIssues
from app.prompts.orchestration import render

# 챕터 검증(continuity_checker)과 같은 감점 기준
_PENALTY = {"high": 30, "medium": 12, "low": 4}


# 모델 없이 하는 검사: 이름이 같은데 설명이 다른 인물, 다른 작품과 연결되지 않은 작품
def rule_checks(request: PackageContinuityRequest) -> list[PackageIssue]:
    issues: list[PackageIssue] = []
    seen: dict[str, list[tuple[str, str]]] = {}
    for work in request.works:
        for c in work.bible.characters:
            if c.name and c.description:
                seen.setdefault(c.name, []).append((work.title, c.description))
    for name, entries in seen.items():
        if len({text.strip() for _, text in entries}) > 1:
            issues.append(
                PackageIssue(
                    type="character_consistency",
                    description=f"'{name}'의 설명이 작품마다 다릅니다. 같은 인물이라면 설정을 맞추세요.",
                    severity="medium",
                    work_titles=[title for title, _ in entries],
                )
            )
    # 연결을 하나도 만들지 않은 패키지는 이 검사를 하지 않습니다.
    if request.links:
        linked = {t for link in request.links for t in (link.from_title, link.to_title)}
        for work in request.works:
            if work.title not in linked:
                issues.append(
                    PackageIssue(
                        type="plot_thread",
                        description=f"「{work.title}」은(는) 다른 작품과 연결되어 있지 않습니다.",
                        severity="low",
                        work_titles=[work.title],
                    )
                )
    return issues


# 100점에서 심각도별 점수를 뺍니다.
def score(issues: list[PackageIssue]) -> int:
    return max(0, 100 - sum(_PENALTY[i.severity] for i in issues))


# 규칙 검사에 모델 검사를 더합니다. 여러 프로젝트가 섞이므로 서버 기본 모델을 씁니다.
async def check_package(llm: LLMClient, request: PackageContinuityRequest) -> PackageContinuityResult:
    issues = rule_checks(request)
    if not llm.is_mock:
        found = await llm.structured(
            system=render("system"),
            prompt=render("package_continuity", request=request),
            schema=PackageIssues,
        )
        issues.extend(found.issues)
    return PackageContinuityResult(issues=issues, score=score(issues))
