package com.storyforge.domain.chapter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 챕터 API의 요청·응답. 사용: ChapterController, ChapterService, PipelineOrchestrator */
public final class ChapterDtos {

    private ChapterDtos() {
    }

    /** 화면에 보일 연속성 검증 결과 */
    public record ContinuityReportDto(List<ContinuityIssue> issues, int score, Instant createdAt) {

        public static ContinuityReportDto from(ContinuityReport r) {
            return r == null ? null : new ContinuityReportDto(r.getIssues(), r.getScore(), r.getCreatedAt());
        }
    }

    /** 챕터 본문과 최근 검증 결과. 생성 SSE의 done 이벤트도 이 모양입니다. */
    public record ChapterResponse(
            Long id, Long projectId, int number, String title, String content,
            ChapterStatus status, String summary, Map<String, Object> generationContext,
            Instant createdAt, ContinuityReportDto continuityReport, boolean needsReview) {

        public static ChapterResponse from(Chapter c, ContinuityReport report) {
            return new ChapterResponse(c.getId(), c.getProject().getId(), c.getNumber(), c.getTitle(),
                    c.getContent(), c.getStatus(), c.getSummary(), c.getGenerationContext(),
                    c.getCreatedAt(), ContinuityReportDto.from(report), c.isNeedsReview());
        }
    }

    /** 생성·수정 이력 한 건 */
    public record ChapterVersionResponse(int version, ChapterVersion.Source source, String title, String content,
                                         Instant createdAt) {

        public static ChapterVersionResponse from(ChapterVersion v) {
            return new ChapterVersionResponse(v.getVersion(), v.getSource(), v.getTitle(), v.getContent(), v.getCreatedAt());
        }
    }

    /** PUT /api/v1/chapters/{id} — 검토 중 사용자 수정 */
    public record UpdateChapterRequest(String title, String content) {
    }

    /** POST /api/v1/chapters/{id}/revise — 인용 구간만 교체. 승인은 하지 않습니다. */
    public record ReviseSpanRequest(String evidence, String suggestion) {
    }
}
