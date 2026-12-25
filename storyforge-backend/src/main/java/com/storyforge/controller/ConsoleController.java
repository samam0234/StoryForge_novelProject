package com.storyforge.controller;

import com.storyforge.domain.community.CommunityDtos.PageResponse;
import com.storyforge.domain.moderation.ConsoleDtos.*;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.moderation.ConsoleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

/**
 * 관리자 콘솔 API. 연결: storyforge-console(core/api.ts) → 이 컨트롤러 → ConsoleService
 * 관리자 확인은 ConsoleService의 각 메서드가 AccountPolicy.requireAdmin으로 합니다.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class ConsoleController {
    private final ConsoleService console;
    private final CurrentUser currentUser;

    public ConsoleController(ConsoleService console, CurrentUser currentUser) {
        this.console = console;
        this.currentUser = currentUser;
    }

    /** 사용자·작품·대기 신고 수와 파이프라인 상태별 프로젝트 수 */
    @GetMapping("/overview")
    public Overview overview() { return console.overview(currentUser.id()); }

    /** 이메일·이름 검색과 정지 여부로 사용자 조회 */
    @GetMapping("/users")
    public PageResponse<UserView> users(@RequestParam(defaultValue = "") @Size(max = 200) String q,
            @RequestParam(required = false) Boolean suspended, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return console.users(q, suspended, page, size, currentUser.id());
    }

    /** 계정 정지 또는 해제 */
    @PutMapping("/users/{id}/suspension")
    public UserView decideUser(@PathVariable Long id, @Valid @RequestBody UserDecision request) {
        return console.decideUser(id, request, currentUser.id());
    }

    /** 신고 여러 건 일괄 처리 */
    @PostMapping("/reports/batch")
    public BatchResult batch(@Valid @RequestBody BatchDecision request) {
        return console.decideBatch(request, currentUser.id());
    }

    /** 관리자 조치 이력 조회 */
    @GetMapping("/audit")
    public PageResponse<AuditView> audit(@RequestParam(required = false) Long actorId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return console.audit(actorId, page, size, currentUser.id());
    }
}
