package com.storyforge.controller;

import com.storyforge.domain.community.CommunityDtos.PageResponse;
import com.storyforge.domain.community.CommunityDtos.UserSummary;
import com.storyforge.domain.moderation.ContentReport;
import com.storyforge.domain.moderation.ModerationDtos.*;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.community.LlmDisclosure;
import com.storyforge.service.moderation.ModerationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 신고, 차단, 관리자 처리. 관리자 여부는 서비스에서 확인합니다.
 * 연결: ModerationService(신고·차단·처리), LlmDisclosure(외부 LLM 안내)
 */
@RestController
@RequestMapping("/api/v1")
public class ModerationController {

    private final ModerationService moderation;
    private final LlmDisclosure llm;
    private final CurrentUser currentUser;

    public ModerationController(ModerationService moderation, LlmDisclosure llm, CurrentUser currentUser) {
        this.moderation = moderation;
        this.llm = llm;
        this.currentUser = currentUser;
    }

    /** 원고가 외부 언어 모델로 나가는지 알림 (로그인 불필요) */
    @GetMapping("/llm-notice")
    public LlmNotice llmNotice() {
        return llm.notice();
    }

    /** 작품·게시글·댓글·사용자 신고 */
    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportReceipt report(@Valid @RequestBody ReportRequest request) {
        return moderation.report(request, currentUser.id());
    }

    /** 사용자 차단 */
    @PutMapping("/users/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@PathVariable Long userId) {
        moderation.block(currentUser.id(), userId);
    }

    /** 차단 해제 */
    @DeleteMapping("/users/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@PathVariable Long userId) {
        moderation.unblock(currentUser.id(), userId);
    }

    /** 내가 차단한 사용자 목록 */
    @GetMapping("/me/blocks")
    public List<UserSummary> blocks() {
        return moderation.blockedUsers(currentUser.id());
    }

    /** 신고 목록 (관리자). 프론트와 관리자 콘솔이 함께 씁니다. */
    @GetMapping("/admin/reports")
    public PageResponse<ReportView> reports(@RequestParam(defaultValue = "OPEN") ContentReport.Status status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return moderation.list(status, page, size, currentUser.id());
    }

    /** 신고 한 건 처리 (관리자) */
    @PutMapping("/admin/reports/{reportId}")
    public ReportView decide(@PathVariable Long reportId, @Valid @RequestBody DecideRequest request) {
        return moderation.decide(reportId, request, currentUser.id());
    }
}
