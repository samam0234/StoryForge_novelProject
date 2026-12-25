package com.storyforge.service.community;

import com.storyforge.domain.activity.ActivityType;
import com.storyforge.domain.community.CommunityDtos.*;
import com.storyforge.domain.community.Post;
import com.storyforge.domain.community.PostRepository;
import com.storyforge.domain.user.AppUser;
import com.storyforge.domain.user.AppUserRepository;
import com.storyforge.exception.NotFoundException;
import com.storyforge.service.auth.AccountPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 창작 라운지 게시글
 * 연결: PostController → 이 클래스 → PostRepository. 추천과 댓글은 EngagementService가 맡습니다.
 */
@Service
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository posts;
    private final AppUserRepository users;
    private final ActivityService activity;
    private final JdbcTemplate jdbc;
    private final AccountPolicy policy;
    private final ContentPolicy contentPolicy;

    public PostService(PostRepository posts, AppUserRepository users, ActivityService activity, JdbcTemplate jdbc,
                       AccountPolicy policy, ContentPolicy contentPolicy) {
        this.contentPolicy = contentPolicy;
        this.policy = policy;
        this.posts = posts;
        this.users = users;
        this.activity = activity;
        this.jdbc = jdbc;
    }

    /** 분류·검색어 목록. 분류가 없으면 전체를 봅니다. */
    public PageResponse<PostCard> list(Post.Category category, String q, int page, int size, Long viewerId) {
        Set<Post.Category> categories = category == null ? EnumSet.allOf(Post.Category.class) : EnumSet.of(category);
        Page<Post> result = posts.search(categories, WorkService.likePattern(q), viewerId == null ? -1L : viewerId,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50), Sort.by(Sort.Direction.DESC, "createdAt")));
        return new PageResponse<>(result.stream().map(PostCard::from).toList(), result.getTotalElements(),
                result.getNumber(), result.getSize());
    }

    /** 프로필의 라운지 글. 숨긴 글은 목록에서 뺍니다. */
    public PageResponse<PostCard> byAuthor(Long authorId, int page, int size) {
        Page<Post> result = posts.findByAuthorIdAndHiddenAtIsNullOrderByCreatedAtDesc(
                authorId, PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50)));
        return new PageResponse<>(result.stream().map(PostCard::from).toList(), result.getTotalElements(),
                result.getNumber(), result.getSize());
    }

    /** 숨김 여부와 관계없이 읽습니다. 없으면 404입니다. */
    public Post load(Long postId) {
        return posts.findWithAuthor(Objects.requireNonNull(postId))
                .orElseThrow(() -> new NotFoundException("게시글을 찾을 수 없습니다: " + postId));
    }

    /** 관리자가 숨긴 글은 작성자와 관리자만 봅니다. */
    public Post loadVisible(Long postId, Long viewerId) {
        Post post = load(postId);
        if (post.isHidden() && !post.getAuthor().getId().equals(viewerId) && !policy.isAdminId(viewerId)) {
            throw new NotFoundException("게시글을 찾을 수 없습니다: " + postId);
        }
        return post;
    }

    /** 상세 조회. 다른 사람이 볼 때만 조회 수를 올립니다. */
    @Transactional
    public PostDetail detail(Long postId, Long viewerId) {
        Post post = loadVisible(postId, viewerId);
        boolean owned = post.getAuthor().getId().equals(viewerId);
        if (!owned) {
            posts.addView(postId);
        }
        boolean liked = viewerId != null && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM post_like WHERE post_id = ? AND user_id = ?)", Boolean.class, postId, viewerId));
        return new PostDetail(PostCard.from(post), post.getContent(), owned, liked, post.isHidden(), post.getUpdatedAt());
    }

    /** 약관 동의와 금지 표현을 확인하고 저장한 뒤 활동을 남깁니다. */
    @Transactional
    public PostCard create(PostRequest request, Long userId) {
        policy.requireTerms(userId);
        contentPolicy.check(request.title(), request.content());
        AppUser author = users.findById(Objects.requireNonNull(userId))
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다."));
        Post post = posts.save(new Post(author, request.category(), request.title().strip(), request.content().strip()));
        activity.recordPost(userId, post, ActivityType.POST_WRITTEN, "라운지에 글 작성");
        return PostCard.from(post);
    }

    /** 작성자만 수정합니다. */
    @Transactional
    public PostCard update(Long postId, PostRequest request, Long userId) {
        contentPolicy.check(request.title(), request.content());
        Post post = loadOwned(postId, userId);
        post.update(request.category(), request.title().strip(), request.content().strip());
        return PostCard.from(post);
    }

    /** 작성자만 삭제합니다. */
    @Transactional
    public void delete(Long postId, Long userId) {
        posts.delete(Objects.requireNonNull(loadOwned(postId, userId)));
    }

    /** 작성자가 아니면 404입니다. */
    private Post loadOwned(Long postId, Long userId) {
        Post post = load(postId);
        if (!post.getAuthor().getId().equals(userId)) {
            throw new NotFoundException("게시글을 찾을 수 없습니다: " + postId);
        }
        return post;
    }
}
