package com.storyforge.controller;

import com.storyforge.domain.chapter.ChapterDtos.ChapterResponse;
import com.storyforge.domain.chapter.ChapterDtos.ChapterVersionResponse;
import com.storyforge.domain.chapter.ChapterDtos.ReviseSpanRequest;
import com.storyforge.domain.chapter.ChapterDtos.UpdateChapterRequest;
import com.storyforge.service.chapter.ChapterService;
import com.storyforge.service.orchestration.PipelineOrchestrator;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 챕터 생성, 검토, 승인 API (파이프라인 3단계).
 * 연결: 조회·직접 수정은 ChapterService, AI와 상태 전이가 필요한 작업은 PipelineOrchestrator가 맡습니다.
 */
@RestController
@RequestMapping("/api/v1")
public class ChapterController {

    private final ChapterService chapterService;
    private final PipelineOrchestrator orchestrator;

    public ChapterController(ChapterService chapterService, PipelineOrchestrator orchestrator) {
        this.chapterService = chapterService;
        this.orchestrator = orchestrator;
    }

    /** 프로젝트의 챕터 목록과 최근 연속성 리포트 */
    @GetMapping("/projects/{projectId}/chapters")
    public List<ChapterResponse> list(@PathVariable Long projectId) {
        return chapterService.list(projectId);
    }

    /**
     * 챕터 생성 SSE 중계 (기획서 §7.2). 이벤트: token, done, error
     * 연결: 프론트 chapter-stream.service.ts ← 이 메서드 ← PipelineOrchestrator ← FastAPI SSE
     */
    @PostMapping(value = "/projects/{projectId}/chapters/{number}/generate",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> generate(@PathVariable Long projectId, @PathVariable int number) {
        return orchestrator.generateChapter(projectId, number);
    }

    /** 챕터 한 건 조회 */
    @GetMapping("/chapters/{chapterId}")
    public ChapterResponse get(@PathVariable Long chapterId) {
        return chapterService.get(chapterId);
    }

    /** 생성·수정 이력 조회 */
    @GetMapping("/chapters/{chapterId}/versions")
    public List<ChapterVersionResponse> versions(@PathVariable Long chapterId) {
        return chapterService.versions(chapterId);
    }

    /** 검토 중인 초안을 직접 수정합니다. 본문이 바뀌면 승인할 때 다시 검증합니다. */
    @PutMapping("/chapters/{chapterId}")
    public ChapterResponse update(@PathVariable Long chapterId, @RequestBody UpdateChapterRequest request) {
        return chapterService.edit(chapterId, request.title(), request.content());
    }

    /** 사용자 승인. 마지막 챕터면 프로젝트가 COMPLETED가 됩니다. */
    @PutMapping("/chapters/{chapterId}/confirm")
    public ChapterResponse confirm(@PathVariable Long chapterId) {
        return orchestrator.confirmChapter(chapterId);
    }

    /** 인용된 구간만 수정 제안으로 바꿉니다. 검토 상태를 유지하고 승인하지 않습니다. */
    @PostMapping("/chapters/{chapterId}/revise")
    public ChapterResponse revise(@PathVariable Long chapterId, @RequestBody ReviseSpanRequest request) {
        return orchestrator.reviseSpan(chapterId, request.evidence(), request.suggestion());
    }
}
