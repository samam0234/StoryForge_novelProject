package com.storyforge.service.orchestration;

import com.storyforge.client.AiDtos.BibleInfo;
import com.storyforge.client.AiDtos.CharacterInfo;
import com.storyforge.client.AiDtos.PreviousChapter;
import com.storyforge.domain.outline.OutlineChapter;
import com.storyforge.exception.InvalidStateException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoryContextHintsTest {

    @Test
    void keepsNamesAndUnresolvedThreadsFromEarlierChapters() {
        var bible = new BibleInfo("등대는 안개 속에서만 불이 켜진다.", null, null,
                List.of(new CharacterInfo("한서윤", "등대지기", null, null, Map.of())));
        var previous = List.of(new PreviousChapter(1, "출발", "한서윤이 등대로 향했다", "문을 열었다"));
        var outline = List.of(
                new OutlineChapter(1, "출발", List.of(), List.of("한서윤"), null, List.of("등대의 불은 아직 꺼져 있다")),
                new OutlineChapter(2, "등대", List.of("등대를 확인한다"), List.of("한서윤"), null, List.of("불을 켠다")));

        assertThat(StoryContextHints.activeNames(bible, previous)).containsExactly("한서윤");
        assertThat(StoryContextHints.openThreads(outline, 2, previous)).containsExactly("1장: 등대의 불은 아직 꺼져 있다");
        assertThat(StoryContextHints.relatedSettings(bible, previous, outline.get(1)))
                .anyMatch(text -> text.contains("등대"));
    }

    @Test
    void replacesOnlyTheQuotedSpan() {
        assertThat(SpanRewrite.replaceOnce("그는 아침에 떠났다. 비가 왔다.", "아침에 떠났다", "저녁에 돌아왔다"))
                .isEqualTo("그는 저녁에 돌아왔다. 비가 왔다.");
        assertThatThrownBy(() -> SpanRewrite.replaceOnce("본문", "없는 문장", "수정"))
                .isInstanceOf(InvalidStateException.class);
        assertThatThrownBy(() -> SpanRewrite.replaceOnce("짧은 문장", "짧은", "가".repeat(900)))
                .isInstanceOf(InvalidStateException.class);
    }
}
