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
 */
final class StoryContextHints {

    private StoryContextHints() {
    }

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

    private static String corpus(List<PreviousChapter> previous) {
        StringBuilder builder = new StringBuilder();
        for (PreviousChapter chapter : previous) {
            builder.append(nullToEmpty(chapter.summary())).append('\n').append(nullToEmpty(chapter.endingExcerpt())).append('\n');
        }
        return builder.toString();
    }

    private static List<String> snippets(String text) {
        if (text == null || text.isBlank()) return List.of();
        List<String> parts = new ArrayList<>();
        for (String part : text.split("[\\n。]")) {
            if (!part.isBlank()) parts.add(part.strip());
        }
        return parts;
    }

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
