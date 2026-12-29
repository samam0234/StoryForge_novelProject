package com.storyforge.domain.chapter;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 챕터 저장소. 사용: ChapterService, ProjectService, ExportService, WorkService, CloneService, PipelineRecovery */
public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    List<Chapter> findByProjectIdOrderByNumber(Long projectId);

    Optional<Chapter> findByProjectIdAndNumber(Long projectId, int number);

    int countByProjectIdAndStatus(Long projectId, ChapterStatus status);

    boolean existsByIdAndProjectOwnerId(Long id, Long ownerId);

    /** 챕터가 속한 프로젝트 ID. OwnershipInterceptor가 권한 검사에 씁니다. */
    @Query("select c.project.id from Chapter c where c.id = :id")
    Optional<Long> findProjectIdById(@Param("id") Long id);

    /** 생성된 챕터가 있는지. PipelineRecovery가 돌아갈 상태를 정할 때 씁니다. */
    boolean existsByProjectId(Long projectId);
}
