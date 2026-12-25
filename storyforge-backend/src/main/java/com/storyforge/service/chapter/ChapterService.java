package com.storyforge.service.chapter;

import com.storyforge.domain.activity.ActivityType;
import com.storyforge.domain.chapter.*;
import com.storyforge.domain.chapter.ChapterDtos.ChapterResponse;
import com.storyforge.domain.chapter.ChapterDtos.ChapterVersionResponse;
import com.storyforge.domain.project.Project;
import com.storyforge.exception.InvalidStateException;
import com.storyforge.exception.NotFoundException;
import com.storyforge.service.community.ActivityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 챕터 원고의 저장, 수정, 이력. AI 호출과 프로젝트 상태 전이는 PipelineOrchestrator가 맡습니다.
 * 저장할 때마다 ChapterVersion(이력)을 남기고, 검증 결과는 ContinuityReport, 작업 기록은 ActivityService로 보냅니다.
 */
@Service
@Transactional(readOnly = true)
public class ChapterService {

    private final ChapterRepository chapters;
    private final ContinuityReportRepository reports;
    private final ChapterVersionRepository versions;
    private final ActivityService activity;

    public ChapterService(ChapterRepository chapters, ContinuityReportRepository reports, ChapterVersionRepository versions,
                          ActivityService activity) {
        this.activity = activity;
        this.chapters = chapters;
        this.reports = reports;
        this.versions = versions;
    }

    /** 챕터 목록과 각 챕터의 최근 리포트 */
    public List<ChapterResponse> list(Long projectId) {
        return chapters.findByProjectIdOrderByNumber(projectId).stream().map(this::toResponse).toList();
    }

    /** 해당 번호보다 앞의 승인된 챕터. 다음 생성의 컨텍스트가 됩니다. */
    public List<Chapter> confirmedBefore(Long projectId, int number) {
        return chapters.findByProjectIdOrderByNumber(projectId).stream()
                .filter(c -> c.getNumber() < number && c.getStatus() == ChapterStatus.CONFIRMED)
                .toList();
    }

    /** 승인된 챕터 수. 다음에 생성할 번호를 정합니다. */
    public int confirmedCount(Long projectId) {
        return chapters.countByProjectIdAndStatus(projectId, ChapterStatus.CONFIRMED);
    }

    /** 엔티티가 필요한 내부 호출용. 없으면 404입니다. */
    public Chapter load(Long chapterId) {
        return chapters.findById(Objects.requireNonNull(chapterId))
                .orElseThrow(() -> new NotFoundException("챕터를 찾을 수 없습니다: " + chapterId));
    }

    /** 챕터 한 건 조회 */
    public ChapterResponse get(Long chapterId) {
        return toResponse(load(chapterId));
    }

    /**
     * 생성 결과를 Draft로 저장하고 Continuity 리포트를 함께 남깁니다.
     * 호출: PipelineOrchestrator.completeChapter
     */
    @Transactional
    public Chapter saveDraft(Project project, int number, String title, String content, String summary,
                             Map<String, Object> generationContext, List<ContinuityIssue> issues, int score) {
        Chapter chapter = chapters.findByProjectIdAndNumber(project.getId(), number)
                .orElseGet(() -> new Chapter(project, number));
        if (chapter.getStatus() == ChapterStatus.CONFIRMED) {
            throw new InvalidStateException("이미 확정된 챕터는 다시 생성할 수 없습니다: " + number);
        }
        chapter.applyDraft(title, content, summary, generationContext);
        chapter = chapters.save(chapter);
        reports.save(new ContinuityReport(chapter, issues, score));
        saveVersion(chapter, ChapterVersion.Source.GENERATED);
        activity.recordProject(project, ActivityType.CHAPTER_GENERATED, number + "장 AI 생성", ActivityService.length(content));
        return chapter;
    }

    /**
     * Clone한 원고를 Draft로 넣습니다. Continuity 리포트는 없으며, 새 주인이 앞 장부터 다시 승인합니다.
     * 호출: CloneService.cloneWork, pullFromUpstream
     */
    @Transactional
    public void importDraft(Project project, int number, String title, String content, String summary, Long sourceWorkId) {
        Chapter chapter = new Chapter(project, number);
        chapter.applyDraft(title, content, summary, Map.of("clonedFromWorkId", sourceWorkId));
        chapter.markNeedsReview();
        saveVersion(chapters.save(chapter), ChapterVersion.Source.CLONED);
    }

    /**
     * 직접 수정과 구간 수정(reviseSpan)이 함께 씁니다.
     * 본문이 바뀌면 needsReview를 켜서 승인 전에 재검증하게 하고, 앞뒤 본문을 비교용으로 남깁니다.
     */
    @Transactional
    public ChapterResponse edit(Long chapterId, String title, String content) {
        Chapter chapter = load(chapterId);
        if (chapter.getStatus() == ChapterStatus.CONFIRMED) {
            throw new InvalidStateException("확정된 챕터는 수정할 수 없습니다.");
        }
        boolean changed = !Objects.equals(chapter.getTitle(), title) || !Objects.equals(chapter.getContent(), content);
        int changedChars = ActivityService.changedChars(chapter.getContent(), content);
        String before = chapter.getContent();
        if (changedChars > 0) {
            chapter.markNeedsReview();
        }
        chapter.edit(title, content);
        if (changed) {
            saveVersion(chapter, ChapterVersion.Source.EDITED);
            activity.remember(activity.recordProject(chapter.getProject(), ActivityType.CHAPTER_EDITED,
                    chapter.getNumber() + "장 직접 수정", changedChars), before, content);
        }
        return toResponse(chapter);
    }

    /**
     * 원본 최신 게시본으로 Draft를 덮어씁니다. 이전 내용은 이력에 남아 되돌릴 수 있고, 승인할 때 다시 검증합니다.
     * 호출: CloneService.pullChapter
     */
    @Transactional
    public void pullFromUpstream(Project project, int number, String title, String content, String summary, Long sourceWorkId) {
        Chapter chapter = chapters.findByProjectIdAndNumber(project.getId(), number).orElse(null);
        if (chapter == null) {
            importDraft(project, number, title, content, summary, sourceWorkId);
            return;
        }
        if (chapter.getStatus() == ChapterStatus.CONFIRMED) {
            throw new InvalidStateException("승인한 챕터는 덮어쓸 수 없습니다.");
        }
        chapter.applyDraft(title, content, summary, Map.of("clonedFromWorkId", sourceWorkId));
        chapter.markNeedsReview();
        saveVersion(chapter, ChapterVersion.Source.CLONED);
    }

    /**
     * 재검증 결과를 저장합니다. 요약을 바꾸고 새 리포트를 남깁니다.
     * 검증을 시작한 뒤 본문이 바뀌었으면(버전 불일치) 저장하지 않습니다.
     */
    @Transactional
    public void applyReview(Long chapterId, long expectedVersion, String summary, List<ContinuityIssue> issues, int score) {
        Chapter chapter = load(chapterId);
        if (chapter.getVersion() != expectedVersion || chapter.getStatus() != ChapterStatus.DRAFT) {
            throw new InvalidStateException("검증하는 동안 본문이 바뀌었습니다. 다시 승인해 주세요.");
        }
        chapter.applyReview(summary);
        reports.save(new ContinuityReport(chapter, issues, score));
    }

    /** 생성·수정 이력 (기획서 §6.4), 최신순 */
    public List<ChapterVersionResponse> versions(Long chapterId) {
        return versions.findByChapterIdOrderByVersionDesc(chapterId).stream().map(ChapterVersionResponse::from).toList();
    }

    /** 현재 제목과 본문을 다음 이력 번호로 저장합니다. */
    private void saveVersion(Chapter chapter, ChapterVersion.Source source) {
        versions.save(new ChapterVersion(chapter, versions.countByChapterId(chapter.getId()) + 1, source));
    }

    /** 최근 리포트를 붙여 응답으로 바꿉니다. */
    public ChapterResponse toResponse(Chapter c) {
        return ChapterResponse.from(c, reports.findFirstByChapterIdOrderByCreatedAtDesc(c.getId()).orElse(null));
    }
}
