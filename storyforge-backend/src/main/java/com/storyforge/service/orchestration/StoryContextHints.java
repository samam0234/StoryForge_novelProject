package com.storyforge.service.orchestration;

import com.storyforge.client.AiDtos.BibleInfo;
import com.storyforge.client.AiDtos.CharacterInfo;
import com.storyforge.client.AiDtos.PreviousChapter;
import com.storyforge.domain.outline.OutlineChapter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 다음 장 컨텍스트에 넣을 인물, 아직 닫히지 않은 복선, 이번 장과 겹치는 설정.
 * 캐릭터 currentState는 바꾸지 않습니다.
 * 호출: PipelineOrchestrator.chapterContext. AI를 부르지 않고 글자 일치만으로 고릅니다.
 */
final class StoryContextHints {

    private StoryContextHints() {
    }

    /** 이전 챕터 요약과 앞 장 끝부분에 이름이 나온 인물 */
    static List<String> activeNames(BibleInfo bible, List<PreviousChapter> previous) {
        String corpus = corpus(previous);
        if (bible.characters() == null || corpus.isBlank()) return List.of();
        List<String> names = new ArrayList<>();
        for (CharacterInfo character : bible.characters()) {
            String name = character.name();
            if (name != null && name.length() >= 2 && corpus.contains(name)) names.add(name);
        }
        return names;
    }

    /** 앞 장 Outline의 연속성 항목 중 아직 요약에 나오지 않은 것 (최대 8개) */
    static List<String> openThreads(List<OutlineChapter> outline, int number, List<PreviousChapter> previous) {
        String corpus = corpus(previous);
        List<String> open = new ArrayList<>();
        for (OutlineChapter chapter : outline) {
            if (chapter.order() >= number || chapter.continuityPoints() == null) continue;
            for (String point : chapter.continuityPoints()) {
                if (point == null || point.isBlank() || corpus.contains(point.strip())) continue;
                open.add(chapter.order() + "장: " + point.strip());
                if (open.size() == 8) return open;
            }
        }
        return open;
    }

    /** 이번 장 Outline과 단어가 많이 겹치는 설정·인물·이전 요약 (최대 5개) */
    static List<String> relatedSettings(BibleInfo bible, List<PreviousChapter> previous, OutlineChapter current) {
        List<String> query = tokens(queryText(current));
        if (query.isEmpty()) return List.of();
        List<Scored> scored = new ArrayList<>();
        for (String snippet : snippets(bible.worldSetting())) score(scored, snippet, query);
        if (bible.characters() != null) {
            for (CharacterInfo character : bible.characters()) {
                score(scored, character.name() + ": " + nullToEmpty(character.description()) + " " + nullToEmpty(character.personality()), query);
            }
        }
        for (PreviousChapter chapter : previous) score(scored, chapter.number() + "장 " + nullToEmpty(chapter.summary()), query);
        return scored.stream()
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(5)
                .map(Scored::text)
                .toList();
    }

    /** 겹치는 단어 수를 점수로 매깁니다. 겹치지 않거나 너무 짧은 조각은 뺍니다. */
    private static void score(List<Scored> scored, String snippet, List<String> query) {
        String text = clip(snippet);
        if (text.length() < 12) return;
        int hits = 0;
        String folded = text.toLowerCase(Locale.ROOT);
        for (String token : query) {
            if (folded.contains(token)) hits++;
        }
        if (hits > 0) scored.add(new Scored(text, hits));
    }

    /** 이번 장 Outline 전체를 검색어로 합칩니다. */
    private static String queryText(OutlineChapter current) {
        StringBuilder builder = new StringBuilder(nullToEmpty(current.title()));
        append(builder, current.beats());
        append(builder, current.characters());
        append(builder, current.continuityPoints());
        builder.append(' ').append(nullToEmpty(current.goals()));
        return builder.toString();
    }

    private static void append(StringBuilder builder, List<String> values) {
        if (values == null) return;
        for (String value : values) builder.append(' ').append(nullToEmpty(value));
    }

    /** 이전 챕터의 요약과 끝부분을 한 덩어리로 합칩니다. */
    private static String corpus(List<PreviousChapter> previous) {
        StringBuilder builder = new StringBuilder();
        for (PreviousChapter chapter : previous) {
            builder.append(nullToEmpty(chapter.summary())).append('\n').append(nullToEmpty(chapter.endingExcerpt())).append('\n');
        }
        return builder.toString();
    }

    /** 세계관을 줄 단위로 나눕니다. */
    private static List<String> snippets(String text) {
        if (text == null || text.isBlank()) return List.of();
        List<String> parts = new ArrayList<>();
        for (String part : text.split("[\\n。]")) {
            if (!part.isBlank()) parts.add(part.strip());
        }
        return parts;
    }

    /** 두 글자 이상인 단어만 중복 없이 뽑습니다. */
    private static List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        for (String token : text.toLowerCase(Locale.ROOT).split("[^0-9A-Za-z가-힣]+")) {
            if (token.length() >= 2 && !tokens.contains(token)) tokens.add(token);
        }
        return tokens;
    }

    private static String clip(String text) {
        String trimmed = text == null ? "" : text.strip().replaceAll("\\s+", " ");
        return trimmed.length() > 180 ? trimmed.substring(0, 180) : trimmed;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private record Scored(String text, int score) {
    }
}
