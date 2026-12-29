package com.storyforge.domain.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 프로젝트 저장소. 사용: ProjectService, ProjectAccess, PipelineRecovery, CloneService, GuideService 등 */
public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    boolean existsByIdAndOwnerId(Long id, Long ownerId);

    /** PipelineRecovery가 생성 중에 멈춘 프로젝트를 찾을 때 씁니다. */
    List<Project> findByStatus(ProjectStatus status);

    long countByOwnerIdAndStatus(Long ownerId, ProjectStatus status);
}
