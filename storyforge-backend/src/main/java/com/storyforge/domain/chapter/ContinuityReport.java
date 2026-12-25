package com.storyforge.domain.chapter;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

/**
 * 챕터 연속성 검증 결과. 생성하거나 재검증할 때마다 한 건씩 쌓이고 화면에는 최근 것만 보입니다.
 * 저장: ChapterService.saveDraft, ChapterService.applyReview
 */
@Entity
@Table(name = "continuity_report")
public class ContinuityReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapter_id", nullable = false)
    private Chapter chapter;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<ContinuityIssue> issues;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private Instant createdAt;

    protected ContinuityReport() {
    }

    public ContinuityReport(Chapter chapter, List<ContinuityIssue> issues, int score) {
        this.chapter = chapter;
        this.issues = issues;
        this.score = score;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Chapter getChapter() { return chapter; }
    public List<ContinuityIssue> getIssues() { return issues; }
    public int getScore() { return score; }
    public Instant getCreatedAt() { return createdAt; }
}
