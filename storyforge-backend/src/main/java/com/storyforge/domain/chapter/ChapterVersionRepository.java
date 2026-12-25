package com.storyforge.domain.chapter;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 챕터 이력 저장소. 사용: ChapterService */
public interface ChapterVersionRepository extends JpaRepository<ChapterVersion, Long> {

    List<ChapterVersion> findByChapterIdOrderByVersionDesc(Long chapterId);

    /** 다음 이력 번호를 매길 때 씁니다. */
    int countByChapterId(Long chapterId);
}
