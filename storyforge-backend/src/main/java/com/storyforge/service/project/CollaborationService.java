package com.storyforge.service.project;

import com.storyforge.domain.activity.ActivityType;
import com.storyforge.domain.community.CommunityDtos.UserSummary;
import com.storyforge.domain.moderation.UserBlockRepository;
import com.storyforge.domain.notification.Notification;
import com.storyforge.domain.project.CollabDtos.CollaboratorView;
import com.storyforge.domain.project.CollabDtos.CommitRequest;
import com.storyforge.domain.project.CollabDtos.CommitView;
import com.storyforge.domain.project.Project;
import com.storyforge.domain.project.ProjectCollaborator;
import com.storyforge.domain.project.ProjectCollaboratorRepository;
import com.storyforge.domain.project.WorkCommit;
import com.storyforge.domain.project.WorkCommitRepository;
import com.storyforge.domain.user.AppUser;
import com.storyforge.domain.user.AppUserRepository;
import com.storyforge.exception.InvalidStateException;
import com.storyforge.exception.NotFoundException;
import com.storyforge.service.community.ActivityService;
import com.storyforge.service.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 함께 창작. 초대는 주인만, 원고와 작업 커밋은 수락한 사람만 봅니다.
 * 상태 머신은 건드리지 않습니다.
 * 연결: CollaborationController → 이 클래스 → ProjectCollaborator, WorkCommit. 초대와 수락은 NotificationService로 알립니다.
 */
@Service
@Transactional(readOnly = true)
public class CollaborationService {

    private final ProjectService projects;
    private final ProjectCollaboratorRepository members;
    private final WorkCommitRepository commits;
    private final AppUserRepository users;
    private final ActivityService activity;
    private final UserBlockRepository blocks;
    private final NotificationService notifications;

    public CollaborationService(ProjectService projects, ProjectCollaboratorRepository members,
                                WorkCommitRepository commits, AppUserRepository users, ActivityService activity,
                                UserBlockRepository blocks, NotificationService notifications) {
        this.blocks = blocks;
        this.notifications = notifications;
        this.projects = projects;
        this.members = members;
        this.commits = commits;
        this.users = users;
        this.activity = activity;
    }

    /** 초대 대기자를 포함한 참여자 목록 */
    public List<CollaboratorView> listMembers(Long projectId) {
        Project project = projects.load(projectId);
        List<ProjectCollaborator> rows = members.findByProjectIdOrderByCreatedAtAsc(projectId);
        Map<Long, AppUser> people = loadUsers(rows.stream().map(item -> item.getUserId()).toList());
        return rows.stream().map(m -> view(m, project.getTitle(), people.get(m.getUserId()))).toList();
    }

    /** 이메일로 가입자를 찾아 초대합니다. 중복 초대와 나를 차단한 사용자는 거절합니다. */
    @Transactional
    public CollaboratorView invite(Long projectId, Long ownerId, String email) {
        Project project = projects.load(projectId);
        if (!ownerId.equals(project.getOwnerId())) {
            throw new InvalidStateException("함께 쓸 사람을 초대할 수 있는 사람은 주인뿐입니다.");
        }
        AppUser invitee = users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("그 이메일로 가입한 사용자가 없습니다."));
        if (invitee.getId().equals(ownerId)) {
            throw new InvalidStateException("자기 자신을 초대할 수 없습니다.");
        }
        if (members.findByProjectIdAndUserId(projectId, invitee.getId()).isPresent()) {
            throw new InvalidStateException("이미 초대했거나 함께 쓰고 있는 사용자입니다.");
        }
        if (blocks.existsByBlockerIdAndBlockedId(invitee.getId(), ownerId)) {
            throw new InvalidStateException("이 사용자를 초대할 수 없습니다.");
        }
        ProjectCollaborator row = members.save(new ProjectCollaborator(projectId, invitee.getId(), ownerId));
        notifications.notify(invitee.getId(), ownerId, Notification.Type.COLLAB_INVITE,
                "「" + project.getTitle() + "」에 함께 쓰자는 초대가 왔습니다.", "/create");
        return view(row, project.getTitle(), invitee);
    }

    /** 초대를 취소하거나 참여자를 내보냅니다 (주인만). */
    @Transactional
    public void remove(Long projectId, Long ownerId, Long userId) {
        Project project = projects.load(projectId);
        if (!ownerId.equals(project.getOwnerId())) {
            throw new InvalidStateException("초대를 거절할 수 있는 사람은 주인뿐입니다.");
        }
        ProjectCollaborator row = members.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new NotFoundException("초대 기록을 찾을 수 없습니다."));
        members.delete(row);
    }

    /** 내가 받은 초대 (이미 수락한 것 포함) */
    public List<CollaboratorView> myInvitations(Long userId) {
        List<ProjectCollaborator> rows = members.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Project> byId = rows.stream().map(item -> item.getProjectId()).distinct()
                .map(projects::load)
                .collect(Collectors.toMap(item -> item.getId(), Function.identity()));
        AppUser me = users.findById(Objects.requireNonNull(userId))
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다."));
        return rows.stream().map(row -> view(row, byId.get(row.getProjectId()).getTitle(), me)).toList();
    }

    /** 수락하면 ProjectAccess.canRead를 통과해 원고를 볼 수 있습니다. */
    @Transactional
    public CollaboratorView accept(Long invitationId, Long userId) {
        ProjectCollaborator row = members.findById(Objects.requireNonNull(invitationId))
                .orElseThrow(() -> new NotFoundException("초대를 찾을 수 없습니다."));
        if (!userId.equals(row.getUserId())) {
            throw new NotFoundException("초대를 찾을 수 없습니다.");
        }
        if (row.getStatus() == ProjectCollaborator.Status.PENDING) {
            row.accept();
        }
        Project project = projects.load(row.getProjectId());
        AppUser me = users.findById(Objects.requireNonNull(userId))
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다."));
        notifications.notify(project.getOwnerId(), userId, Notification.Type.COLLAB_ACCEPT,
                me.getDisplayName() + "님이 「" + project.getTitle() + "」 초대를 수락했습니다.", "/projects/" + project.getId() + "/activity");
        return view(row, project.getTitle(), me);
    }

    /** 대기 중인 초대만 거절할 수 있습니다. */
    @Transactional
    public void decline(Long invitationId, Long userId) {
        ProjectCollaborator row = members.findById(Objects.requireNonNull(invitationId))
                .orElseThrow(() -> new NotFoundException("초대를 찾을 수 없습니다."));
        if (!userId.equals(row.getUserId()) || row.getStatus() != ProjectCollaborator.Status.PENDING) {
            throw new NotFoundException("초대를 찾을 수 없습니다.");
        }
        members.delete(row);
    }

    /** 작업 커밋 목록 (최신순) */
    public List<CommitView> listCommits(Long projectId) {
        projects.load(projectId);
        List<WorkCommit> rows = commits.findByProjectIdOrderByCreatedAtDesc(projectId);
        Map<Long, AppUser> people = loadUsers(rows.stream().map(item -> item.getAuthorId()).distinct().toList());
        return rows.stream().map(c -> commitView(c, people.get(c.getAuthorId()))).toList();
    }

    /** 작업 커밋 한 건 */
    public CommitView getCommit(Long projectId, Long commitId) {
        projects.load(projectId);
        WorkCommit row = commits.findByIdAndProjectId(commitId, projectId)
                .orElseThrow(() -> new NotFoundException("작업 커밋을 찾을 수 없습니다."));
        return commitView(row, users.findById(row.getAuthorId()).orElse(null));
    }

    /** 메시지와 인용 구간을 직전 커밋에 이어 저장하고, 작성자의 활동으로 기록합니다. */
    @Transactional
    public CommitView commit(Long projectId, Long authorId, CommitRequest request) {
        Project project = projects.load(projectId);
        WorkCommit.Target target = WorkCommit.Target.valueOf(request.target());
        Integer chapter = request.chapterNumber();
        if (target == WorkCommit.Target.CHAPTER && (chapter == null || chapter < 1)) {
            throw new InvalidStateException("챕터 작업은 장 번호가 필요합니다.");
        }
        if (target != WorkCommit.Target.CHAPTER) {
            chapter = null;
        }
        String quote = blankToNull(request.quote());
        Integer start = request.startOffset();
        Integer end = request.endOffset();
        if (quote == null) {
            start = null;
            end = null;
        } else if (start != null || end != null) {
            if (start == null || end == null || start < 0 || end < start || end > quote.length()) {
                throw new InvalidStateException("표시 구간이 인용문 밖입니다.");
            }
        }
        Long parent = commits.findFirstByProjectIdOrderByCreatedAtDesc(projectId).map(item -> item.getId()).orElse(null);
        WorkCommit saved = commits.save(new WorkCommit(projectId, authorId, parent, request.message().strip(),
                target, chapter, start, end, quote));
        int chars = quote == null ? 0 : (end != null && start != null ? end - start : quote.length());
        activity.recordFor(authorId, project, ActivityType.WORK_COMMITTED, "작업 커밋", chars);
        return commitView(saved, users.findById(Objects.requireNonNull(authorId)).orElse(null));
    }

    /** 목록에 나온 사용자를 한 번에 조회합니다. */
    private Map<Long, AppUser> loadUsers(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(ids).stream().collect(Collectors.toMap(item -> item.getId(), Function.identity()));
    }

    private static CollaboratorView view(ProjectCollaborator row, String title, AppUser user) {
        return new CollaboratorView(row.getId(), row.getProjectId(), title,
                user == null ? new UserSummary(row.getUserId(), "알 수 없음", null) : UserSummary.from(user),
                row.getStatus().name(), row.getCreatedAt());
    }

    private static CommitView commitView(WorkCommit row, AppUser author) {
        return new CommitView(row.getId(), row.getProjectId(),
                author == null ? new UserSummary(row.getAuthorId(), "알 수 없음", null) : UserSummary.from(author),
                row.getParentId(), row.getMessage(), row.getTarget().name(), row.getChapterNumber(),
                row.getStartOffset(), row.getEndOffset(), row.getQuote(), row.getCreatedAt());
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
