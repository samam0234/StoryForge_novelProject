package com.storyforge.domain.chapter;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 연속성 리포트 저장소. 사용: ChapterService */
public interface ContinuityReportRepository extends JpaRepository<ContinuityReport, Long> {

    /** 가장 최근 검증 결과 */
    Optional<ContinuityReport> findFirstByChapterIdOrderByCreatedAtDesc(Long chapterId);
}
