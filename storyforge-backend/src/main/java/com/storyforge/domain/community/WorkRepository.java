package com.storyforge.domain.community;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 게시 작품 저장소. 추천·Clone·공유·조회 수는 동시 요청에도 정확하도록 DB에서 바로 더합니다.
 * 사용: service/community 전체, ModerationService, ProjectService(게시 여부)
 */
public interface WorkRepository extends JpaRepository<Work, Long> {

    /** 게시판 검색. 공개 작품만 보이고 숨긴 작품과 차단한 작가는 뺍니다. */
    @Query(value = """
            select w from Work w join fetch w.author
            where w.visibility = com.storyforge.domain.community.Work$Visibility.PUBLIC
              and w.kind = :kind
              and w.hiddenAt is null
              and w.author.id not in (select b.blockedId from com.storyforge.domain.moderation.UserBlock b where b.blockerId = :viewer)
              and (:genre = '' or w.genre = :genre)
              and (:like = '' or lower(w.title) like :like escape '\\'
                   or lower(coalesce(w.synopsis, '')) like :like escape '\\'
                   or lower(coalesce(w.tags, '')) like :like escape '\\')
            """,
            countQuery = """
            select count(w) from Work w
            where w.visibility = com.storyforge.domain.community.Work$Visibility.PUBLIC
              and w.kind = :kind
              and w.hiddenAt is null
              and w.author.id not in (select b.blockedId from com.storyforge.domain.moderation.UserBlock b where b.blockerId = :viewer)
              and (:genre = '' or w.genre = :genre)
              and (:like = '' or lower(w.title) like :like escape '\\'
                   or lower(coalesce(w.synopsis, '')) like :like escape '\\'
                   or lower(coalesce(w.tags, '')) like :like escape '\\')
            """)
    Page<Work> board(@Param("kind") Work.Kind kind, @Param("genre") String genre, @Param("like") String like,
                     @Param("viewer") Long viewer, Pageable pageable);

    @EntityGraph(attributePaths = "author")
    List<Work> findByAuthorIdOrderByUpdatedAtDesc(Long authorId);

    @EntityGraph(attributePaths = "author")
    List<Work> findByAuthorIdAndVisibilityAndHiddenAtIsNullOrderByPublishedAtDesc(Long authorId, Work.Visibility visibility);

    /** 작가까지 함께 읽습니다. 권한 확인과 카드 변환에 씁니다. */
    @EntityGraph(attributePaths = "author")
    @Query("select w from Work w where w.id = :id")
    Optional<Work> findWithAuthor(@Param("id") Long id);

    @EntityGraph(attributePaths = "author")
    @Query("select w from Work w where w.id in :ids")
    List<Work> findAllWithAuthor(@Param("ids") Collection<Long> ids);

    /** 여러 작품의 파생작을 한 번에 조회합니다 (Clone 네트워크). */
    @EntityGraph(attributePaths = "author")
    List<Work> findByParentWorkIdIn(Collection<Long> parentIds);

    /** 이 프로젝트로 게시한 작품 (프로젝트당 하나) */
    Optional<Work> findByProjectId(Long projectId);

    @Query("select w.id from Work w where w.projectId = :projectId")
    Optional<Long> findIdByProjectId(@Param("projectId") Long projectId);

    @EntityGraph(attributePaths = "author")
    List<Work> findTop12ByVisibilityAndHiddenAtIsNullOrderByPublishedAtDesc(Work.Visibility visibility);

    /** 작가가 받은 추천 합계 (프로필·업적) */
    @Query("select coalesce(sum(w.likeCount), 0) from Work w where w.author.id = :authorId")
    long sumLikes(@Param("authorId") Long authorId);

    /** 작가의 작품이 Clone된 횟수 합계 (프로필·업적) */
    @Query("select coalesce(sum(w.cloneCount), 0) from Work w where w.author.id = :authorId")
    long sumClones(@Param("authorId") Long authorId);

    long countByAuthorIdAndKind(Long authorId, Work.Kind kind);

    long countByAuthorIdAndVisibilityAndHiddenAtIsNull(Long authorId, Work.Visibility visibility);

    @Modifying
    @Query("update Work w set w.likeCount = w.likeCount + :delta where w.id = :id")
    void addLikes(@Param("id") Long id, @Param("delta") int delta);

    @Modifying
    @Query("update Work w set w.cloneCount = w.cloneCount + 1 where w.id = :id")
    void addClone(@Param("id") Long id);

    @Modifying
    @Query("update Work w set w.shareCount = w.shareCount + 1 where w.id = :id")
    void addShare(@Param("id") Long id);

    @Modifying
    @Query("update Work w set w.viewCount = w.viewCount + 1 where w.id = :id")
    void addView(@Param("id") Long id);

    @Modifying
    @Query("update Work w set w.commentCount = :count where w.id = :id")
    void setCommentCount(@Param("id") Long id, @Param("count") int count);

    @Query("select w.likeCount from Work w where w.id = :id")
    int likeCount(@Param("id") Long id);

    @Query("select w.cloneCount from Work w where w.id = :id")
    int cloneCount(@Param("id") Long id);

    @Query("select w.shareCount from Work w where w.id = :id")
    int shareCount(@Param("id") Long id);

    @Query("select w.viewCount from Work w where w.id = :id")
    long viewCount(@Param("id") Long id);

    /** 최근 반응 점수 순 ID (이슈 게시판). 추천 3, 댓글 2, Clone 5, 공유 2점 */
    @Query(value = """
            SELECT w.id
            FROM work w
                     LEFT JOIN (SELECT work_id, count(*) c FROM work_like WHERE created_at > :since GROUP BY work_id) l ON l.work_id = w.id
                     LEFT JOIN (SELECT work_id, count(*) c FROM comment WHERE work_id IS NOT NULL AND created_at > :since GROUP BY work_id) m ON m.work_id = w.id
                     LEFT JOIN (SELECT work_id, count(*) c FROM work_clone WHERE created_at > :since GROUP BY work_id) k ON k.work_id = w.id
                     LEFT JOIN (SELECT work_id, count(*) c FROM work_share WHERE created_at > :since GROUP BY work_id) s ON s.work_id = w.id
            WHERE w.visibility = 'PUBLIC'
              AND w.hidden_at IS NULL
              AND COALESCE(l.c, 0) + COALESCE(m.c, 0) + COALESCE(k.c, 0) + COALESCE(s.c, 0) > 0
            ORDER BY COALESCE(l.c, 0) * 3 + COALESCE(m.c, 0) * 2 + COALESCE(k.c, 0) * 5 + COALESCE(s.c, 0) * 2 DESC, w.published_at DESC
            LIMIT 12
            """, nativeQuery = true)
    List<Long> trendingIds(@Param("since") Instant since);
}
