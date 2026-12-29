package com.storyforge.domain.outline;

import java.util.List;

/**
 * Outline의 챕터 한 칸 (기획서 §6.2, §10)
 * DB(JSON), API 응답, FastAPI 요청이 모두 이 모양을 함께 씁니다. 필드를 바꾸면 storyforge-ai 스키마도 맞춰야 합니다.
 */
public record OutlineChapter(
        int order,
        String title,
        List<String> beats,
        List<String> characters,
        String goals,
        List<String> continuityPoints) {
}
