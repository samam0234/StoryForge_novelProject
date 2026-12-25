package com.storyforge.domain.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 공동 창작자 저장소. 사용: CollaborationService, ProjectAccess, ProjectService */
public interface ProjectCollaboratorRepository extends JpaRepository<ProjectCollaborator, Long> {

    Optional<ProjectCollaborator> findByProjectIdAndUserId(Long projectId, Long userId);

    boolean existsByProjectIdAndUserIdAndStatus(Long projectId, Long userId, ProjectCollaborator.Status status);

    List<ProjectCollaborator> findByProjectIdOrderByCreatedAtAsc(Long projectId);

    List<ProjectCollaborator> findByUserIdOrderByCreatedAtDesc(Long userId);
}
