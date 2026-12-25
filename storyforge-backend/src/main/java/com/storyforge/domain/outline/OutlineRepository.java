package com.storyforge.domain.outline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Outline 저장소. 사용: OutlineService, ProjectService, WorkService, StoryScoutService */
public interface OutlineRepository extends JpaRepository<Outline, Long> {

    Optional<Outline> findByProjectId(Long projectId);
}
