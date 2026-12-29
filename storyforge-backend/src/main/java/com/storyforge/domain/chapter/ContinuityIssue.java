package com.storyforge.domain.chapter;

/**
 * 기획서 §10: issues[] (type, description, severity)
 * evidence는 본문 인용, reference는 어긋난 설정, suggestion은 수정 제안입니다. 인용과 제안은 구간 수정(reviseSpan)에 쓰입니다.
 * 만드는 곳: FastAPI 연속성 검증, 저장: ContinuityReport.issues(JSON)
 */
public record ContinuityIssue(String type, String description, String severity,
                              String evidence, String reference, String suggestion) {
    public ContinuityIssue(String type, String description, String severity) {
        this(type, description, severity, null, null, null);
    }
}
