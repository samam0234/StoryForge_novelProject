package com.storyforge.controller;

import com.storyforge.domain.community.CommunityDtos.*;
import com.storyforge.domain.community.Post;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.community.EngagementService;
import com.storyforge.service.community.PostService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 창작 라운지 게시글
 * 연결: 글은 PostService, 추천과 댓글은 EngagementService. 댓글 수정·삭제는 WorkController의 /comments가 함께 처리합니다.
 */
@RestController
@RequestMapping("/api/v1/posts")
public class PostController {

    private final PostService posts;
    private final EngagementService engagement;
    private final CurrentUser currentUser;

    public PostController(PostService posts, EngagementService engagement, CurrentUser currentUser) {
        this.posts = posts;
        this.engagement = engagement;
        this.currentUser = currentUser;
    }

    /** 분류·검색어로 글 목록 조회 (로그인 불필요) */
    @GetMapping
    public PageResponse<PostCard> list(@RequestParam(required = false) Post.Category category,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return posts.list(category, q, page, size, currentUser.idOrNull());
    }

    /** 글 상세. 작성자가 아니면 조회 수가 오릅니다. */
    @GetMapping("/{postId}")
    public PostDetail detail(@PathVariable Long postId) {
        return posts.detail(postId, currentUser.idOrNull());
    }

    /** 글 작성 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostCard create(@Valid @RequestBody PostRequest request) {
        return posts.create(request, currentUser.id());
    }

    /** 글 수정 (작성자만) */
    @PutMapping("/{postId}")
    public PostCard update(@PathVariable Long postId, @Valid @RequestBody PostRequest request) {
        return posts.update(postId, request, currentUser.id());
    }

    /** 글 삭제 (작성자만) */
    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long postId) {
        posts.delete(postId, currentUser.id());
    }

    /** 추천 */
    @PutMapping("/{postId}/like")
    public LikeResponse like(@PathVariable Long postId) {
        return engagement.likePost(postId, currentUser.id());
    }

    /** 추천 취소 */
    @DeleteMapping("/{postId}/like")
    public LikeResponse unlike(@PathVariable Long postId) {
        return engagement.unlikePost(postId, currentUser.id());
    }

    /** 댓글 목록 */
    @GetMapping("/{postId}/comments")
    public List<CommentView> comments(@PathVariable Long postId) {
        return engagement.postComments(postId, currentUser.idOrNull());
    }

    /** 댓글·답글 작성 */
    @PostMapping("/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentView comment(@PathVariable Long postId, @Valid @RequestBody CommentRequest request) {
        return engagement.commentOnPost(postId, request, currentUser.id());
    }
}
