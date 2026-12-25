package com.storyforge.domain.community;

import jakarta.persistence.*;

/**
 * 게시된 챕터 본문. 승인된 Chapter를 복사한 것이라 이후 프로젝트 수정의 영향을 받지 않습니다.
 * 다루는 곳: WorkService(게시·동기화·수정), CloneService(복제·비교), PackageContinuityService(요약 전달)
 */
@Entity
@Table(name = "work_chapter")
public class WorkChapter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false)
    private Work work;

    @Column(nullable = false)
    private int number;

    private String title;

    @Column(columnDefinition = "text")
    private String content;

    /** Clone할 때 다음 챕터 생성 컨텍스트로 넘길 요약 */
    @Column(columnDefinition = "text")
    private String summary;

    protected WorkChapter() {
    }

    public WorkChapter(Work work, int number) {
        this.work = work;
        this.number = number;
    }

    /** 프로젝트에서 가져온 내용으로 덮어씁니다. */
    public void apply(String title, String content, String summary) {
        this.title = title;
        this.content = content;
        this.summary = summary;
    }

    /** 작가가 게시본만 직접 고칩니다. 요약은 그대로 둡니다. */
    public void edit(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public Long getId() { return id; }
    public int getNumber() { return number; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getSummary() { return summary; }
}
