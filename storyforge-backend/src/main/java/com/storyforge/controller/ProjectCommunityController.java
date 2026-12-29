package com.storyforge.controller;

import com.storyforge.domain.activity.ActivityDtos.ReviewView;
import com.storyforge.domain.activity.ActivityDtos.WorkGraph;
import com.storyforge.domain.community.CommunityDtos.PublishRequest;
import com.storyforge.domain.community.CommunityDtos.UpstreamCompare;
import com.storyforge.domain.community.CommunityDtos.WorkCard;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.community.ActivityService;
import com.storyforge.service.community.CloneService;
import com.storyforge.service.community.WorkService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 내 프로젝트의 게시, 작업 기록, 원본 비교. 소유자 검사는 OwnershipInterceptor가 합니다.
 * 연결: 게시는 WorkService, 원본 비교·가져오기는 CloneService, 작업 기록은 ActivityService
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public class ProjectCommunityController {

    private final WorkService workService;
    private final CloneService cloneService;
    private final ActivityService activity;
    private final CurrentUser currentUser;

    public ProjectCommunityController(WorkService workService, CloneService cloneService, ActivityService activity,
                                      CurrentUser currentUser) {
        this.workService = workService;
        this.cloneService = cloneService;
        this.activity = activity;
        this.currentUser = currentUser;
    }

    /** 승인된 챕터를 작품으로 처음 게시 */
    @PostMapping("/publish")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkCard publish(@PathVariable Long projectId, @Valid @RequestBody PublishRequest request) {
        return workService.publish(projectId, request, currentUser.id());
    }

    /** 작업 한 건의 앞뒤 본문 비교 (참여자만) */
    @GetMapping("/activity/{eventId}/review")
    public ReviewView review(@PathVariable Long projectId, @PathVariable Long eventId) {
        return activity.review(projectId, eventId);
    }

    /** 프로젝트 작업 그래프 (수동·에이전트 비율) */
    @GetMapping("/activity")
    public WorkGraph activity(@PathVariable Long projectId) {
        return activity.projectGraph(projectId);
    }

    /** 원본 최신 게시본의 챕터를 내 Draft로 가져옵니다. 이전 내용은 이력에 남습니다. */
    @PostMapping("/upstream/chapters/{number}/pull")
    public UpstreamCompare pull(@PathVariable Long projectId, @PathVariable int number) {
        return cloneService.pullChapter(projectId, number, currentUser.id());
    }

    /** 원본의 새 리비전을 확인했다고 표시 */
    @PutMapping("/upstream/acknowledge")
    public UpstreamCompare acknowledge(@PathVariable Long projectId) {
        return cloneService.acknowledge(projectId, currentUser.id());
    }

    /** Clone한 프로젝트와 원본 최신 게시본 비교 */
    @GetMapping("/upstream")
    public UpstreamCompare upstream(@PathVariable Long projectId) {
        return cloneService.compare(projectId, currentUser.id());
    }
}
