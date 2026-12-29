package com.storyforge.service.bible;

import com.storyforge.domain.bible.BibleDtos.BibleSnapshot;
import com.storyforge.domain.bible.BibleDtos.BibleVersionResponse;
import com.storyforge.domain.bible.Character;
import com.storyforge.domain.bible.StoryBible;
import com.storyforge.domain.bible.StoryBibleRepository;
import com.storyforge.domain.bible.StoryBibleVersion;
import com.storyforge.domain.bible.StoryBibleVersionRepository;
import com.storyforge.domain.project.Project;
import com.storyforge.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Story Bible 저장과 조회. 상태 검사는 하지 않으므로 호출하는 쪽에서 먼저 확인합니다.
 * 호출: BibleController(조회), PipelineOrchestrator(생성·수정·확정), CloneService(복제), WorkService(게시 스냅샷), StoryScoutService
 */
@Service
@Transactional(readOnly = true)
public class BibleService {

    private final StoryBibleRepository bibles;
    private final StoryBibleVersionRepository versions;

    public BibleService(StoryBibleRepository bibles, StoryBibleVersionRepository versions) {
        this.bibles = bibles;
        this.versions = versions;
    }

    /** 없을 수 있을 때 씁니다. */
    public Optional<StoryBible> find(Long projectId) {
        return bibles.findByProjectId(projectId);
    }

    /** 없으면 404입니다. */
    public StoryBible get(Long projectId) {
        return find(projectId)
                .orElseThrow(() -> new NotFoundException("Story Bible이 아직 없습니다: project " + projectId));
    }

    /** 버전 이력 (최신순) */
    public List<BibleVersionResponse> versions(Long projectId) {
        return versions.findByBibleProjectIdOrderByVersionDesc(projectId).stream()
                .map(v -> new BibleVersionResponse(v.getVersion(), v.getCreatedAt(), v.getSnapshot()))
                .toList();
    }

    /** 생성·편집 모두 전체 교체 후 버전을 올립니다 (기획서 §6.1 버전 관리). */
    @Transactional
    public StoryBible replace(Project project, String worldSetting, String theme, String tone,
                              List<Character> characters) {
        StoryBible bible = find(project.getId()).orElseGet(() -> new StoryBible(project));
        bible.replace(worldSetting, theme, tone, characters);
        project.touch();
        StoryBible saved = Objects.requireNonNull(bibles.save(bible));
        versions.save(new StoryBibleVersion(saved, BibleSnapshot.from(saved)));
        return saved;
    }
}
