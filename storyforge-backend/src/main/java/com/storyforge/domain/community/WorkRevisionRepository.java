package com.storyforge.domain.community;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 게시본 이력 저장소. 사용: WorkService */
public interface WorkRevisionRepository extends JpaRepository<WorkRevision, Long> {

    List<WorkRevision> findByWorkIdOrderByRevisionDesc(Long workId);
}
