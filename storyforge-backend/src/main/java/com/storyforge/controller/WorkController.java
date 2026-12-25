package com.storyforge.controller;

import com.storyforge.domain.activity.ActivityDtos.WorkGraph;
import com.storyforge.domain.community.CommunityDtos.*;
import com.storyforge.domain.community.Work;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.community.*;
import com.storyforge.service.project.ExportService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 게시 작품: 게시판, 읽기, 수정, 추천, 댓글, Clone, 공유. 읽기는 로그인 없이도 됩니다 (SecurityConfig).
 * 연결: WorkService(게시본), EngagementService(추천·댓글), CloneService(Clone), ShareService(공유), ActivityService(작업 그래프)
 */
@RestController
@RequestMapping("/api/v1")
public class WorkController {

    private final WorkService workService;
    private final CloneService cloneService;
    private final ShareService shareService;
    private final EngagementService engagement;
    private final ActivityService activity;
    private final CurrentUser currentUser;

    public WorkController(WorkService workService, CloneService cloneService, ShareService shareService,
                          EngagementService engagement, ActivityService activity, CurrentUser currentUser) {
        this.workService = workService;
        this.cloneService = cloneService;
        this.shareService = shareService;
        this.engagement = engagement;
        this.activity = activity;
        this.currentUser = currentUser;
    }

    /** 종류·장르·검색어·정렬로 게시판 조회 */
    @GetMapping("/works")
    public PageResponse<WorkCard> board(@RequestParam Work.Kind kind, @RequestParam(required = false) String genre,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) String sort,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return workService.board(kind, genre, q, sort, page, size, currentUser.idOrNull());
    }

    /** 작품 상세. 작가가 아니면 조회 수가 오릅니다. */
    @GetMapping("/works/{workId}")
    public WorkDetail detail(@PathVariable Long workId) {
        return workService.detail(workId, currentUser.idOrNull());
    }

    /** 게시된 챕터 읽기와 앞뒤 챕터 번호 */
    @GetMapping("/works/{workId}/chapters/{number}")
    public WorkChapterResponse chapter(@PathVariable Long workId, @PathVariable int number) {
        return workService.chapter(workId, number, currentUser.idOrNull());
    }

    /** 작품 정보(제목·공개 범위·Clone 정책 등) 수정 */
    @PutMapping("/works/{workId}")
    public WorkCard update(@PathVariable Long workId, @Valid @RequestBody UpdateWorkRequest request) {
        return workService.update(workId, request, currentUser.id());
    }

    /** 게시본 본문 직접 수정. 프로젝트 원고는 그대로입니다. */
    @PutMapping("/works/{workId}/chapters/{number}")
    public WorkChapterResponse editChapter(@PathVariable Long workId, @PathVariable int number,
                                           @Valid @RequestBody UpdateWorkChapterRequest request) {
        return workService.editChapter(workId, number, request, currentUser.id());
    }

    /**
     * 프로젝트에서 승인된 챕터를 다시 가져옵니다.
     * 가져올 때마다 게시본 리비전이 하나 오릅니다.
     */
    @PostMapping("/works/{workId}/sync")
    public WorkCard sync(@PathVariable Long workId, @Valid @RequestBody SyncWorkRequest request) {
        return workService.sync(workId, request, currentUser.id());
    }

    /** 게시본 삭제 (작가만) */
    @DeleteMapping("/works/{workId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long workId) {
        workService.delete(workId, currentUser.id());
    }

    /** 게시본 편집 중 AI 이어쓰기 제안. 저장하지 않습니다. */
    @PostMapping("/works/{workId}/chapters/{number}/complete")
    public SuggestionResponse complete(@PathVariable Long workId, @PathVariable int number,
                                       @Valid @RequestBody CompleteRequest request) {
        return workService.complete(workId, number, request, currentUser.id());
    }

    /** 내려받기는 로그인이 필요합니다. 작가가 허용하지 않으면 409입니다. */
    @GetMapping("/works/{workId}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long workId, @RequestParam String format) {
        ExportService.ExportFile file = workService.export(workId, format, currentUser.id());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .body(file.bytes());
    }

    /** 작업 그래프: 수동·에이전트 비율, 날짜별 막대, 기록 표 */
    @GetMapping("/works/{workId}/activity")
    public WorkGraph activity(@PathVariable Long workId) {
        workService.loadVisible(workId, currentUser.idOrNull());
        return activity.workGraph(workId);
    }

    // ───────────── 추천 ─────────────

    /** 추천 */
    @PutMapping("/works/{workId}/like")
    public LikeResponse like(@PathVariable Long workId) {
        return engagement.likeWork(workId, currentUser.id());
    }

    /** 추천 취소 */
    @DeleteMapping("/works/{workId}/like")
    public LikeResponse unlike(@PathVariable Long workId) {
        return engagement.unlikeWork(workId, currentUser.id());
    }

    // ───────────── 댓글 ─────────────

    /** 작품 댓글 목록 */
    @GetMapping("/works/{workId}/comments")
    public List<CommentView> comments(@PathVariable Long workId) {
        return engagement.workComments(workId, currentUser.idOrNull());
    }

    /** 작품에 댓글·답글 작성 */
    @PostMapping("/works/{workId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentView comment(@PathVariable Long workId, @Valid @RequestBody CommentRequest request) {
        return engagement.commentOnWork(workId, request, currentUser.id());
    }

    /** 댓글 수정 (작성자만). 게시글 댓글도 이 경로를 씁니다. */
    @PutMapping("/comments/{commentId}")
    public CommentView editComment(@PathVariable Long commentId, @Valid @RequestBody CommentEditRequest request) {
        return engagement.editComment(commentId, request, currentUser.id());
    }

    /** 댓글 삭제 (작성자 또는 글 주인). 게시글 댓글도 이 경로를 씁니다. */
    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@PathVariable Long commentId) {
        engagement.deleteComment(commentId, currentUser.id());
    }

    // ───────────── Clone ─────────────

    /** 작품을 내 프로젝트로 복제 */
    @PostMapping("/works/{workId}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    public CloneResponse cloneWork(@PathVariable Long workId, @Valid @RequestBody CloneRequest request) {
        return cloneService.cloneWork(workId, request, currentUser.id());
    }

    /** 원본에서 갈라진 파생작 트리 */
    @GetMapping("/works/{workId}/network")
    public CloneNetwork network(@PathVariable Long workId) {
        return cloneService.network(workId, currentUser.idOrNull());
    }

    // ───────────── 공유 ─────────────

    /** 공유 기록과 방문 집계용 토큰 생성 */
    @PostMapping("/works/{workId}/shares")
    @ResponseStatus(HttpStatus.CREATED)
    public ShareCreated share(@PathVariable Long workId, @Valid @RequestBody ShareRequest request) {
        return shareService.share(workId, request, currentUser.id());
    }

    /** 공유 기록과 방문 수 */
    @GetMapping("/works/{workId}/shares")
    public ShareGraph shares(@PathVariable Long workId) {
        return shareService.graph(workId, currentUser.idOrNull());
    }

    /** 공유 링크 방문 집계 (로그인 불필요) */
    @PostMapping("/shares/{token}/visit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void visit(@PathVariable String token) {
        shareService.visit(token);
    }
}
