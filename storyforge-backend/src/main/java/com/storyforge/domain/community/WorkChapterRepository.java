package com.storyforge.domain.community;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 게시 챕터 저장소. 사용: WorkService, CloneService, PackageContinuityService */
public interface WorkChapterRepository extends JpaRepository<WorkChapter, Long> {

    List<WorkChapter> findByWorkIdOrderByNumber(Long workId);

    Optional<WorkChapter> findByWorkIdAndNumber(Long workId, int number);
}
