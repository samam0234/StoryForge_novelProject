package com.storyforge.domain.bible;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Story Bible 이력 저장소. 사용: BibleService */
public interface StoryBibleVersionRepository extends JpaRepository<StoryBibleVersion, Long> {

    List<StoryBibleVersion> findByBibleProjectIdOrderByVersionDesc(Long projectId);
}
