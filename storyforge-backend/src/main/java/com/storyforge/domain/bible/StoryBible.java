package com.storyforge.domain.bible;

import com.storyforge.domain.project.Project;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 프로젝트마다 하나인 세계관·주제·톤·인물 설정. 모든 생성과 연속성 검증의 기준입니다.
 * 연결: Project 1:1, Character 1:N. 저장은 BibleService.replace가 하고 이력은 StoryBibleVersion에 남습니다.
 */
@Entity
@Table(name = "story_bible")
public class StoryBible {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, unique = true)
    private Project project;

    @Column(columnDefinition = "text")
    private String worldSetting;

    @Column(columnDefinition = "text")
    private String theme;

    @Column(columnDefinition = "text")
    private String tone;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "bible", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Character> characters = new ArrayList<>();

    protected StoryBible() {
    }

    public StoryBible(Project project) {
        this.project = project;
        this.version = 0;
        this.updatedAt = Instant.now();
    }

    /** 내용과 캐릭터 목록을 통째로 교체하고 버전을 올립니다. */
    public void replace(String worldSetting, String theme, String tone, List<Character> newCharacters) {
        this.worldSetting = worldSetting;
        this.theme = theme;
        this.tone = tone;
        this.characters.clear();
        for (Character c : newCharacters) {
            c.attachTo(this);
            this.characters.add(c);
        }
        this.version++;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public String getWorldSetting() { return worldSetting; }
    public String getTheme() { return theme; }
    public String getTone() { return tone; }
    public int getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Character> getCharacters() { return characters; }
}
