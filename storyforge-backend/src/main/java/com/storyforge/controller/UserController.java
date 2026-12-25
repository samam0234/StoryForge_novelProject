package com.storyforge.controller;

import com.storyforge.domain.activity.ActivityDtos.AchievementView;
import com.storyforge.domain.activity.ActivityDtos.ActivityEntry;
import com.storyforge.domain.activity.ActivityDtos.Contributions;
import com.storyforge.domain.community.CommunityDtos.*;
import com.storyforge.domain.user.AuthDtos.UserResponse;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.community.AchievementService;
import com.storyforge.service.community.ActivityService;
import com.storyforge.service.community.IssueService;
import com.storyforge.service.community.PostService;
import com.storyforge.service.community.ProfileService;
import com.storyforge.service.community.WorkService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 공개 프로필, 활동 잔디, 업적, 이슈 게시판, 계정 설정
 * 연결: ProfileService(프로필·계정), WorkService·PostService(작품·글), ActivityService(잔디·내역), AchievementService(업적), IssueService(이슈)
 */
@RestController
@RequestMapping("/api/v1")
public class UserController {

    private final ProfileService profiles;
    private final PostService posts;
    private final WorkService works;
    private final ActivityService activity;
    private final AchievementService achievements;
    private final IssueService issues;
    private final CurrentUser currentUser;

    public UserController(ProfileService profiles, PostService posts, WorkService works, ActivityService activity,
                          AchievementService achievements, IssueService issues, CurrentUser currentUser) {
        this.profiles = profiles;
        this.posts = posts;
        this.works = works;
        this.activity = activity;
        this.achievements = achievements;
        this.issues = issues;
        this.currentUser = currentUser;
    }

    /** 공개 프로필과 통계 */
    @GetMapping("/users/{userId}")
    public Profile profile(@PathVariable Long userId) {
        return profiles.profile(userId, currentUser.idOrNull());
    }

    /** 그 사용자의 공개 작품 */
    @GetMapping("/users/{userId}/works")
    public List<WorkCard> works(@PathVariable Long userId) {
        profiles.requireExists(userId);
        return works.publicWorksOf(userId);
    }

    /** 그 사용자의 라운지 글 */
    @GetMapping("/users/{userId}/posts")
    public PageResponse<PostCard> posts(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        profiles.requireExists(userId);
        return posts.byAuthor(userId, page, size);
    }

    /** 최근 53주 활동 잔디와 연속 활동일 */
    @GetMapping("/users/{userId}/contributions")
    public Contributions contributions(@PathVariable Long userId) {
        profiles.requireExists(userId);
        return activity.contributions(userId);
    }

    /** 활동 내역. 본인이 아니면 공개 작품·게시글에 연결된 기록만 돌려줍니다. */
    @GetMapping("/users/{userId}/activity")
    public PageResponse<ActivityEntry> activity(@PathVariable Long userId, @RequestParam(required = false) String date,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        profiles.requireExists(userId);
        return activity.feed(userId, userId.equals(currentUser.idOrNull()), date, Math.max(page, 0), Math.clamp(size, 1, 50));
    }

    /** 업적 목록과 진행도 */
    @GetMapping("/users/{userId}/achievements")
    public List<AchievementView> achievements(@PathVariable Long userId) {
        profiles.requireExists(userId);
        return achievements.list(userId);
    }

    /** 이슈 게시판: 인기 작품, 달성 축하, 새 작품 */
    @GetMapping("/issues")
    public IssueBoard issues() {
        return issues.board();
    }

    // ───────────── 계정 ─────────────

    /** 내 작품 전체 (비공개 포함) */
    @GetMapping("/me/works")
    public List<WorkCard> myWorks() {
        return works.mine(currentUser.id());
    }

    /** 표시 이름·소개·웹사이트·색상 수정 */
    @PutMapping("/me/profile")
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return profiles.update(currentUser.id(), request);
    }

    /** 현재 버전 이용약관 동의 */
    @PutMapping("/me/terms")
    public UserResponse acceptTerms() {
        return profiles.acceptTerms(currentUser.id());
    }

    /** 비밀번호 변경. 이전에 발급한 토큰은 모두 무효가 됩니다. */
    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        profiles.changePassword(currentUser.id(), request);
    }

    /**
     * 본문이 필요해 DELETE 대신 POST를 씁니다.
     * 비밀번호를 다시 확인하고 계정을 삭제합니다.
     */
    @PostMapping("/me/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        profiles.delete(currentUser.id(), request);
    }
}
