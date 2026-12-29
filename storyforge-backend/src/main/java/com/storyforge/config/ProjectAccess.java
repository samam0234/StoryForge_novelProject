package com.storyforge.config;

import com.storyforge.domain.project.ProjectCollaborator;
import com.storyforge.domain.project.ProjectCollaboratorRepository;
import com.storyforge.domain.project.ProjectRepository;
import org.springframework.stereotype.Component;

/**
 * 프로젝트 읽기 권한. 주인과 초대를 수락한 공동 창작자만 원고를 봅니다.
 * 호출: OwnershipInterceptor(요청 검사), ProjectService(역할 표시·주인 확인), StoryScoutService(웹소켓)
 */
@Component
public class ProjectAccess {

    private final ProjectRepository projects;
    private final ProjectCollaboratorRepository collaborators;

    public ProjectAccess(ProjectRepository projects, ProjectCollaboratorRepository collaborators) {
        this.projects = projects;
        this.collaborators = collaborators;
    }

    /** 설정 변경·삭제처럼 주인만 하는 작업의 기준 (project.owner_id) */
    public boolean isOwner(Long projectId, Long userId) {
        return userId != null && projects.existsByIdAndOwnerId(projectId, userId);
    }

    /** 주인이거나 초대를 수락한 사람(project_collaborator)이면 참입니다. */
    public boolean canRead(Long projectId, Long userId) {
        return isOwner(projectId, userId)
                || (userId != null && collaborators.existsByProjectIdAndUserIdAndStatus(
                projectId, userId, ProjectCollaborator.Status.ACCEPTED));
    }
}
