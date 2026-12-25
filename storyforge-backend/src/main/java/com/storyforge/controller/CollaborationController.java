package com.storyforge.controller;

import com.storyforge.domain.project.CollabDtos.CollaboratorView;
import com.storyforge.domain.project.CollabDtos.CommitRequest;
import com.storyforge.domain.project.CollabDtos.CommitView;
import com.storyforge.domain.project.CollabDtos.InviteRequest;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.project.CollaborationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 함께 창작. 프로젝트 경로는 OwnershipInterceptor가 참여자를 확인합니다.
 * 연결: CollaborationService → project_collaborator, work_commit 테이블
 */
@RestController
@RequestMapping("/api/v1")
public class CollaborationController {

    private final CollaborationService collaboration;
    private final CurrentUser currentUser;

    public CollaborationController(CollaborationService collaboration, CurrentUser currentUser) {
        this.collaboration = collaboration;
        this.currentUser = currentUser;
    }

    /** 초대한 사람과 함께 쓰는 사람 목록 */
    @GetMapping("/projects/{projectId}/collaborators")
    public List<CollaboratorView> members(@PathVariable Long projectId) {
        return collaboration.listMembers(projectId);
    }

    /** 이메일로 초대 (주인만). 상대에게 알림이 갑니다. */
    @PostMapping("/projects/{projectId}/collaborators")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaboratorView invite(@PathVariable Long projectId, @Valid @RequestBody InviteRequest request) {
        return collaboration.invite(projectId, currentUser.id(), request.email());
    }

    /** 초대 취소 또는 참여자 내보내기 (주인만) */
    @DeleteMapping("/projects/{projectId}/collaborators/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long projectId, @PathVariable Long userId) {
        collaboration.remove(projectId, currentUser.id(), userId);
    }

    /** 작업 커밋 목록 (최신순) */
    @GetMapping("/projects/{projectId}/commits")
    public List<CommitView> commits(@PathVariable Long projectId) {
        return collaboration.listCommits(projectId);
    }

    /** 작업 커밋 한 건 */
    @GetMapping("/projects/{projectId}/commits/{commitId}")
    public CommitView commit(@PathVariable Long projectId, @PathVariable Long commitId) {
        return collaboration.getCommit(projectId, commitId);
    }

    /** 작업 커밋 남기기. 원고를 바꾸지 않고 메시지와 인용 구간만 기록합니다. */
    @PostMapping("/projects/{projectId}/commits")
    @ResponseStatus(HttpStatus.CREATED)
    public CommitView addCommit(@PathVariable Long projectId, @Valid @RequestBody CommitRequest request) {
        return collaboration.commit(projectId, currentUser.id(), request);
    }

    /** 내가 받은 초대 목록 */
    @GetMapping("/me/invitations")
    public List<CollaboratorView> invitations() {
        return collaboration.myInvitations(currentUser.id());
    }

    /** 초대 수락. 이때부터 원고를 볼 수 있습니다. */
    @PostMapping("/me/invitations/{invitationId}/accept")
    public CollaboratorView accept(@PathVariable Long invitationId) {
        return collaboration.accept(invitationId, currentUser.id());
    }

    /** 대기 중인 초대 거절 */
    @DeleteMapping("/me/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@PathVariable Long invitationId) {
        collaboration.decline(invitationId, currentUser.id());
    }
}
