package com.storyforge.domain.moderation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** 신고 저장소. 사용: ModerationService, ConsoleService */
public interface ContentReportRepository extends JpaRepository<ContentReport, Long> {

    /** 운영 조치를 한 번에 하나씩 처리하도록 moderation_guard 행을 잠급니다. 트랜잭션이 끝나면 풀립니다. */
    @Query(value = "SELECT id FROM moderation_guard WHERE id = 1 FOR UPDATE", nativeQuery = true)
    int lockOperations();

    @EntityGraph(attributePaths = "reporter")
    Page<ContentReport> findByStatusOrderByCreatedAtDescIdDesc(ContentReport.Status status, Pageable pageable);

    /** 같은 사람이 같은 대상을 이미 신고했는지 확인합니다. */
    Optional<ContentReport> findFirstByReporterIdAndTargetTypeAndTargetIdAndStatus(
            Long reporterId, ContentReport.TargetType targetType, Long targetId, ContentReport.Status status);

    @EntityGraph(attributePaths = "reporter")
    List<ContentReport> findByTargetTypeAndTargetIdAndStatus(ContentReport.TargetType targetType, Long targetId,
                                                             ContentReport.Status status);

    long countByTargetTypeAndTargetIdAndStatus(ContentReport.TargetType targetType, Long targetId, ContentReport.Status status);
}
