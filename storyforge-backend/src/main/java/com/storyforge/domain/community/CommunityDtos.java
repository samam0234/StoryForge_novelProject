package com.storyforge.domain.community;

import com.storyforge.domain.bible.BibleDtos.BibleSnapshot;
import com.storyforge.domain.outline.OutlineChapter;
import com.storyforge.domain.user.AppUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * 커뮤니티 API 계약. 다른 사람에게 보이는 사용자 정보에는 이메일을 넣지 않습니다.
 * 사용: Work·Post·Package·User·ProjectCommunity 컨트롤러와 service/community. 엔티티 → 응답 변환은 각 record의 from이 합니다.
 */
public final class CommunityDtos {

    private CommunityDtos() {
    }

    /** 다른 사람에게 보이는 최소 사용자 정보 */
    public record UserSummary(Long id, String displayName, String avatarColor) {

        public static UserSummary from(AppUser u) {
            return new UserSummary(u.getId(), u.getDisplayName(), u.getAvatarColor());
        }
    }

    /** 목록 API 공통 페이지 응답 */
    public record PageResponse<T>(List<T> items, long total, int page, int size) {
    }

    /** 게시판·프로필·이슈 목록이 함께 쓰는 작품 카드 */
    public record WorkCard(
            Long id, Work.Kind kind, Work.PackageType packageType, String title, String synopsis, String genre,
            List<String> tags, UserSummary author, Work.Visibility visibility, Work.ClonePolicy clonePolicy,
            int revision, int chapterCount, int charCount, int likeCount, int commentCount, int cloneCount,
            int shareCount, long viewCount, Long parentWorkId, String parentTitle,
            boolean hidden, Instant publishedAt, Instant updatedAt, String coverUrl) {

        public static WorkCard from(Work w) {
            return new WorkCard(w.getId(), w.getKind(), w.getPackageType(), w.getTitle(), w.getSynopsis(), w.getGenre(),
                    splitTags(w.getTags()), UserSummary.from(w.getAuthor()), w.getVisibility(), w.getClonePolicy(),
                    w.getRevision(), w.getChapterCount(), w.getCharCount(), w.getLikeCount(), w.getCommentCount(),
                    w.getCloneCount(), w.getShareCount(), w.getViewCount(), w.getParentWorkId(), w.getParentTitle(),
                    w.isHidden(), w.getPublishedAt(), w.getUpdatedAt(), w.getCoverUrl());
        }

        private static List<String> splitTags(String tags) {
            return tags == null || tags.isBlank() ? List.of()
                    : Arrays.stream(tags.split(",")).map(t -> t.strip()).filter(t -> !t.isEmpty()).toList();
        }
    }

    public record ChapterEntry(int number, String title, int chars) {
    }

    /** 게시본 변경 이력 한 줄 */
    public record RevisionEntry(int revision, String message, int chapterCount, int charCount, Instant createdAt) {

        public static RevisionEntry from(WorkRevision r) {
            return new RevisionEntry(r.getRevision(), r.getMessage(), r.getChapterCount(), r.getCharCount(), r.getCreatedAt());
        }
    }

    /** 패키지에 묶인 작품 한 건 */
    public record PackageItemView(Long id, int position, PackageItem.Role role, String note,
                                  PackageItem.Status status, WorkCard work) {

        public static PackageItemView from(PackageItem i) {
            return new PackageItemView(i.getId(), i.getPosition(), i.getRole(), i.getNote(), i.getStatus(),
                    WorkCard.from(i.getMember()));
        }
    }

    /** 패키지 안 작품 사이의 관계선 */
    public record PackageLinkView(Long id, Long fromItemId, Long toItemId, PackageLink.Type type, String label) {

        public static PackageLinkView from(PackageLink l) {
            return new PackageLinkView(l.getId(), l.getFromItemId(), l.getToItemId(), l.getLinkType(), l.getLabel());
        }
    }

    public record CharacterAppearance(Long workId, String workTitle, String description) {
    }

    /** 통합 인물 사전 항목. 둘 이상의 작품에 나오면 crossover입니다. */
    public record PackageCharacter(String name, boolean crossover, List<CharacterAppearance> appearances) {
    }

    /** 패키지 상세: 공용 노트, 구성 작품, 관계선, 통합 인물 사전 */
    public record PackageView(String worldNote, List<PackageItemView> items, List<PackageLinkView> links,
                              List<PackageCharacter> characters) {
    }

    /** 작품 상세. bible과 outline은 작가가 Clone을 허용한 범위까지만 채웁니다. */
    public record WorkDetail(
            WorkCard card, boolean owned, boolean liked, boolean downloadable, Long projectId,
            List<WorkClone.Mode> cloneModes, List<ChapterEntry> chapters, BibleSnapshot bible,
            List<OutlineChapter> outline, List<RevisionEntry> revisions, PackageView packageView,
            List<WorkCard> inPackages) {
    }

    /** 게시된 챕터 본문과 앞뒤 챕터 번호 */
    public record WorkChapterResponse(int number, String title, String content, Integer previous, Integer next) {
    }

    /** POST /projects/{id}/publish */
    public record PublishRequest(
            @NotNull Work.Kind kind,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String synopsis,
            @Size(max = 100) String genre,
            @Size(max = 300) String tags,
            @NotNull Work.Visibility visibility,
            @NotNull Work.ClonePolicy clonePolicy,
            boolean downloadable) {
    }

    /** PUT /works/{id} */
    public record UpdateWorkRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String synopsis,
            @Size(max = 100) String genre,
            @Size(max = 300) String tags,
            @NotNull Work.Visibility visibility,
            @NotNull Work.ClonePolicy clonePolicy,
            boolean downloadable,
            Work.PackageType packageType,
            @Size(max = 20000) String worldNote,
            @Size(max = 500) String coverUrl) {
    }

    /** 이어쓰기 제안 요청. 커서 앞뒤 본문을 보냅니다. */
    public record CompleteRequest(@Size(max = 8000) String before, @Size(max = 2000) String after) {
    }

    public record SuggestionResponse(String suggestion) {
    }

    public record UpdateWorkChapterRequest(
            @Size(max = 200) String title,
            @NotNull String content,
            @Size(max = 300) String message) {
    }

    public record SyncWorkRequest(@Size(max = 300) String message) {
    }

    public record LikeResponse(boolean liked, int likeCount) {
    }

    // ───────────── Clone ─────────────

    public record CloneRequest(@NotNull WorkClone.Mode mode, @Size(max = 200) String title) {
    }

    public record CloneResponse(Long projectId, WorkClone.Mode mode, int revision) {
    }

    /** Clone 네트워크의 작품 하나. parentId가 원본입니다. */
    public record NetworkNode(Long workId, Long parentId, String title, UserSummary author, int revision,
                              int likeCount, int cloneCount, boolean current) {
    }

    /** Clone 기록 한 건. 파생작을 게시했으면 derivedWorkId가 있습니다. */
    public record CloneEntry(UserSummary user, WorkClone.Mode mode, int revision, Instant createdAt, Long derivedWorkId) {
    }

    public record CloneNetwork(Long rootId, List<NetworkNode> nodes, long world, long plot, long full,
                               List<CloneEntry> clones) {
    }

    /** 원본과 내 챕터 비교. state: SAME, CHANGED, ONLY_LOCAL, ONLY_UPSTREAM */
    public record UpstreamChapter(int number, String upstreamTitle, String localTitle, String state, int changedChars,
                                  String upstreamContent, String localContent) {
    }

    /** 원본 비교 결과. available이 false면 원본을 볼 수 없습니다. */
    public record UpstreamCompare(Long workId, String title, WorkClone.Mode mode, int clonedRevision, int currentRevision,
                                  boolean available, List<UpstreamChapter> chapters) {
    }

    // ───────────── 공유 ─────────────

    public record ShareRequest(@NotNull WorkShare.Channel channel, @Size(max = 200) String target) {
    }

    public record ShareEntry(Long id, UserSummary user, WorkShare.Channel channel, String target, int visitCount,
                             Instant createdAt) {

        public static ShareEntry from(WorkShare s) {
            return new ShareEntry(s.getId(), UserSummary.from(s.getUser()), s.getChannel(), s.getTarget(),
                    s.getVisitCount(), s.getCreatedAt());
        }
    }

    public record ShareCreated(ShareEntry share, String token) {
    }

    public record ShareGraph(int total, int visits, List<ShareEntry> items) {
    }

    // ───────────── 패키지포지 ─────────────

    public record CreatePackageRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String synopsis,
            @Size(max = 100) String genre,
            @Size(max = 300) String tags,
            @NotNull Work.PackageType packageType,
            @Size(max = 20000) String worldNote,
            @NotNull Work.Visibility visibility,
            @NotEmpty List<Long> memberWorkIds) {
    }

    public record AddItemRequest(@NotNull Long memberWorkId, @NotNull PackageItem.Role role, @Size(max = 500) String note) {
    }

    public record UpdateItemRequest(@NotNull PackageItem.Role role, @Size(max = 500) String note) {
    }

    public record ReorderRequest(@NotEmpty List<Long> itemIds) {
    }

    public record AddLinkRequest(@NotNull Long fromItemId, @NotNull Long toItemId, @NotNull PackageLink.Type type,
                                 @Size(max = 200) String label) {
    }

    /** 패키지 연속성 검사 결과. skippedTitles는 설정을 볼 수 없어 건너뛴 작품입니다. */
    public record PackageReportView(List<PackageReport.Issue> issues, int score, List<String> skippedTitles, Instant createdAt) {
    }

    /** 내 작품을 패키지에 넣고 싶다는 요청 한 건 */
    public record PackageRequest(Long itemId, Long packageId, String packageTitle, UserSummary requester, WorkCard work,
                                 Instant createdAt) {
    }

    public record DecideRequest(boolean approve) {
    }

    // ───────────── 게시글·댓글 ─────────────

    public record PostRequest(@NotNull Post.Category category, @NotBlank @Size(max = 200) String title,
                              @NotBlank @Size(max = 20000) String content) {
    }

    public record PostCard(Long id, Post.Category category, String title, UserSummary author, int likeCount,
                           int commentCount, long viewCount, Instant createdAt) {

        public static PostCard from(Post p) {
            return new PostCard(p.getId(), p.getCategory(), p.getTitle(), UserSummary.from(p.getAuthor()),
                    p.getLikeCount(), p.getCommentCount(), p.getViewCount(), p.getCreatedAt());
        }
    }

    public record PostDetail(PostCard card, String content, boolean owned, boolean liked, boolean hidden, Instant updatedAt) {
    }

    public record CommentRequest(@NotBlank @Size(max = 2000) String content, Long parentId) {
    }

    public record CommentEditRequest(@NotBlank @Size(max = 2000) String content) {
    }

    /** 댓글 한 건과 보는 사람의 수정·삭제 권한 */
    public record CommentView(Long id, Long parentId, UserSummary author, String content, boolean hidden, boolean canEdit,
                              boolean canDelete, Instant createdAt, Instant updatedAt) {
    }

    // ───────────── 이슈 ─────────────

    /** 달성 축하 한 건 (IssueEvent) */
    public record Celebration(Long id, IssueEvent.Metric metric, int threshold, String message, WorkCard work,
                              Instant createdAt) {
    }

    public record IssueBoard(List<WorkCard> trending, List<Celebration> celebrations, List<WorkCard> fresh) {
    }

    // ───────────── 프로필·계정 ─────────────

    public record ProfileStats(long works, long likesReceived, long clonesReceived, long posts, long comments,
                               long achievements) {
    }

    /** 공개 프로필. 이메일은 넣지 않습니다. */
    public record Profile(UserSummary user, String bio, String website, Instant joinedAt, boolean self,
                          boolean blockedByMe, boolean suspended, ProfileStats stats) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 100) String displayName,
            @Size(max = 500) String bio,
            @Size(max = 300) @Pattern(regexp = "^$|^https?://\\S+$", message = "http 또는 https 주소여야 합니다") String website,
            @Pattern(regexp = "^$|^#[0-9a-fA-F]{6}$", message = "#RRGGBB 형식이어야 합니다") String avatarColor) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    public record DeleteAccountRequest(@NotBlank String password) {
    }
}
