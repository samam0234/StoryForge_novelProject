"""반복 루프가 지속되면 스트림을 중단해 추론 시간과 중복 원고 저장을 줄입니다."""
# 연결: AiTaskOrchestrator.generate_chapter → RepetitionGuard(생성 중 감시), drop_repeated_sentences(생성 후 정리)
import re
from collections import Counter

from app.core.ollama import LLMError


# 챕터 하나를 생성하는 동안 나온 긴 문장의 횟수를 셉니다. 생성할 때마다 새로 만듭니다.
class RepetitionGuard:
    def __init__(self) -> None:
        self.pending = ""
        self.sentences: Counter[str] = Counter()

    # 조각을 이어 붙여 완성된 문장만 셉니다. 공백을 뺀 40자 미만 문장은 자연스러운 반복일 수 있어 넘어갑니다.
    def feed(self, chunk: str) -> None:
        self.pending += chunk
        pieces = re.split(r"(?<=[.!?。])\s+|\n+", self.pending)
        self.pending = pieces.pop()
        for sentence in pieces:
            normalized = re.sub(r"\s+", "", sentence)
            if len(normalized) < 40:
                continue
            self.sentences[normalized] += 1
            # 뒤 구간이 앞 문장을 한두 번 되풀이한 것은 drop_repeated_sentences가 지웁니다.
            # 같은 문장이 세 번 나오거나 되풀이가 쌓이면 루프로 보고 멈춥니다.
            repeats = sum(count - 1 for count in self.sentences.values())
            if self.sentences[normalized] >= 3 or repeats >= 4:
                raise LLMError("같은 긴 문장이 반복되어 생성을 중단했습니다. 장면 목표를 구체화한 뒤 다시 생성하세요.")
        # 문장 구분 없이 반복하는 출력도 제한합니다.
        tail = re.sub(r"\s+", "", self.pending[-2000:])
        for width in (80, 120, 160, 240):
            if len(tail) >= width * 2 and tail[-width:] * 2 == tail[-width * 2:]:
                raise LLMError("본문이 반복 루프에 빠져 생성을 중단했습니다. 다시 생성하세요.")


def drop_repeated_sentences(text: str) -> str:
    """이미 나온 긴 문장은 첫 번만 남깁니다. 문단 경계는 유지합니다."""
    seen: set[str] = set()
    paragraphs: list[str] = []
    for paragraph in text.split("\n\n"):
        sentences = re.split(r"(?<=[.!?。])\s+", paragraph.strip())
        kept: list[str] = []
        for sentence in sentences:
            key = re.sub(r"\s+", "", sentence)
            if len(key) >= 24 and key in seen:
                continue
            if len(key) >= 24:
                seen.add(key)
            if sentence:
                kept.append(sentence)
        if kept:
            paragraphs.append(" ".join(kept))
    return "\n\n".join(paragraphs)
