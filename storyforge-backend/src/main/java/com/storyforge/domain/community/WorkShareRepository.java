package com.storyforge.domain.community;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 공유 기록 저장소. 사용: ShareService */
public interface WorkShareRepository extends JpaRepository<WorkShare, Long> {

    @EntityGraph(attributePaths = "user")
    List<WorkShare> findTop500ByWorkIdOrderByCreatedAtDesc(Long workId);

    /** 방문 수를 올립니다. 0을 돌려주면 없는 토큰입니다. */
    @Modifying
    @Query("update WorkShare s set s.visitCount = s.visitCount + 1 where s.token = :token")
    int addVisit(@Param("token") String token);
}
