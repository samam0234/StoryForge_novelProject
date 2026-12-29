package com.storyforge.service.orchestration;

import com.storyforge.domain.chapter.ChapterRepository;
import com.storyforge.domain.project.Project;
import com.storyforge.domain.project.ProjectRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.storyforge.domain.project.ProjectStatus.*;

/**
 * 생성 도중 서버가 종료되면 프로젝트가 CHAPTER_GENERATING에 남습니다.
 * AI 응답 제한(180초)보다 오래 갱신되지 않은 행만 되돌립니다. 다른 서버에서 진행 중인 생성은 유지합니다.
 * 연결: 서버 시작 때와 1분마다 실행 → ProjectRepository.findByStatus → PipelineStateMachine으로 복귀
 */
@Component
public class PipelineRecovery implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PipelineRecovery.class);

    private final ProjectRepository projects;
    private final ChapterRepository chapters;
    private final PipelineStateMachine stateMachine;

    public PipelineRecovery(ProjectRepository projects, ChapterRepository chapters, PipelineStateMachine stateMachine) {
        this.projects = projects;
        this.chapters = chapters;
        this.stateMachine = stateMachine;
    }

    /** 서버가 다시 뜬 직후 한 번 실행합니다. */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        recoverStuckProjects();
    }

    /** 챕터가 하나라도 있으면 CHAPTER_REVIEW, 없으면 첫 챕터 전이므로 OUTLINE_CONFIRMED로 돌아갑니다. */
    @Transactional
    @Scheduled(fixedDelay = 60_000)
    public int recoverStuckProjects() {
        Instant cutoff = Instant.now().minus(Duration.ofSeconds(210));
        List<Project> stuck = projects.findByStatus(CHAPTER_GENERATING);
        int recovered = 0;
        for (Project p : stuck) {
            if (p.getUpdatedAt() != null && p.getUpdatedAt().isAfter(cutoff)) {
                continue;
            }
            stateMachine.transition(p, chapters.existsByProjectId(p.getId()) ? CHAPTER_REVIEW : OUTLINE_CONFIRMED);
            log.warn("생성 중 종료된 프로젝트 복구: project={}, status={}", p.getId(), p.getStatus());
            recovered++;
        }
        return recovered;
    }
}
