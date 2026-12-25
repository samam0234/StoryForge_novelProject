package com.storyforge.domain.outline;

import com.storyforge.domain.project.Project;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 프로젝트마다 하나인 챕터별 줄거리 계획. 챕터 목록을 JSON 한 칸에 저장합니다.
 * 저장: OutlineService.replace. 챕터 생성 컨텍스트와 전체 장 수 계산의 기준입니다.
 */
@Entity
@Table(name = "outline")
public class Outline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, unique = true)
    private Project project;

    /** 기획서 §10: chapters[] (order, title, beats, characters, goals, continuityPoints) */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<OutlineChapter> chapters = new ArrayList<>();

    @Column(nullable = false)
    private Instant updatedAt;

    protected Outline() {
    }

    public Outline(Project project) {
        this.project = project;
        this.updatedAt = Instant.now();
    }

    public void replaceChapters(List<OutlineChapter> chapters) {
        this.chapters = new ArrayList<>(chapters);
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public List<OutlineChapter> getChapters() { return chapters; }
    public Instant getUpdatedAt() { return updatedAt; }
}
