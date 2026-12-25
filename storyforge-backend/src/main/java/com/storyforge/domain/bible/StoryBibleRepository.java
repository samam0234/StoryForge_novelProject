package com.storyforge.domain.bible;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Story Bible 저장소. 사용: BibleService */
public interface StoryBibleRepository extends JpaRepository<StoryBible, Long> {

    /** 인물까지 한 번에 읽습니다. */
    @EntityGraph(attributePaths = "characters")
    Optional<StoryBible> findByProjectId(Long projectId);
}
