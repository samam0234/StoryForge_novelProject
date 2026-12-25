package com.storyforge.controller;

import com.storyforge.domain.bible.BibleDtos.BibleResponse;
import com.storyforge.domain.bible.BibleDtos.BibleVersionResponse;
import com.storyforge.domain.bible.BibleDtos.GenerateBibleRequest;
import com.storyforge.domain.bible.BibleDtos.UpdateBibleRequest;
import com.storyforge.service.bible.BibleService;
import com.storyforge.service.orchestration.PipelineOrchestrator;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Story Bible API (파이프라인 1단계).
 * 연결: 조회는 BibleService, 상태가 걸린 생성·수정·확정은 PipelineOrchestrator가 맡습니다.
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/bible")
public class BibleController {

    private final BibleService bibleService;
    private final PipelineOrchestrator orchestrator;

    public BibleController(BibleService bibleService, PipelineOrchestrator orchestrator) {
        this.bibleService = bibleService;
        this.orchestrator = orchestrator;
    }

    /** 현재 Bible 조회. 아직 없으면 404입니다. */
    @GetMapping
    public BibleResponse get(@PathVariable Long projectId) {
        return BibleResponse.from(bibleService.get(projectId));
    }

    /** 버전 이력 (기획서 §6.1), 최신순 */
    @GetMapping("/versions")
    public List<BibleVersionResponse> versions(@PathVariable Long projectId) {
        return bibleService.versions(projectId);
    }

    /** 사용자가 직접 수정한 내용으로 전체 교체 (BIBLE_DRAFT에서만) */
    @PutMapping
    public BibleResponse update(@PathVariable Long projectId, @Valid @RequestBody UpdateBibleRequest request) {
        return orchestrator.updateBible(projectId, request);
    }

    /** 사용자 프롬프트로 AI 초안 생성 → FastAPI /internal/generate/bible */
    @PostMapping("/generate")
    public BibleResponse generate(@PathVariable Long projectId, @Valid @RequestBody GenerateBibleRequest request) {
        return orchestrator.generateBible(projectId, request.prompt());
    }

    /** BIBLE_DRAFT → BIBLE_CONFIRMED (기획서 §11 목록 밖 보조 엔드포인트) */
    @PutMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable Long projectId) {
        orchestrator.confirmBible(projectId);
    }
}
