package com.storyforge.service.community;

import com.storyforge.domain.activity.ActivityDtos.*;
import com.storyforge.domain.activity.ActivityEvent;
import com.storyforge.domain.activity.ActivityEventRepository;
import com.storyforge.domain.activity.ActivityReview;
import com.storyforge.domain.activity.ActivityReviewRepository;
import com.storyforge.domain.activity.ActivityType;
import com.storyforge.domain.community.CommunityDtos.PageResponse;
import com.storyforge.domain.community.Post;
import com.storyforge.domain.community.Work;
import com.storyforge.domain.community.WorkRepository;
import com.storyforge.domain.project.Project;
import com.storyforge.domain.project.ProjectRepository;
import com.storyforge.exception.InvalidStateException;
import com.storyforge.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 작업 기록 저장과 조회. 작업 그래프(수동·에이전트)와 활동 잔디가 같은 기록을 씁니다.
 * docs/plan/community.md "작업 그래프"
 * 기록: PipelineOrchestrator, ChapterService와 커뮤니티 서비스들이 record*를 부릅니다. 저장할 때마다 업적 재계산 신호를 보냅니다.
 * 조회: UserController(잔디·내역), WorkController·ProjectCommunityController(작업 그래프)
 */
@Service
@Transactional(readOnly = true)
public class ActivityService {

    private static final Set<ActivityType> AUTHORING = Arrays.stream(ActivityType.values())
            .filter(t -> t.authoring())
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(ActivityType.class)));
    private static final int WEEKS = 53;

    private final ActivityEventRepository events;
    private final ActivityReviewRepository reviews;
    private final WorkRepository works;
    private final ProjectRepository projects;
    private final ApplicationEventPublisher publisher;
    private final ZoneId zone;

    public ActivityService(ActivityEventRepository events, ActivityReviewRepository reviews, WorkRepository works,
                           ProjectRepository projects, ApplicationEventPublisher publisher,
                           @Value("${storyforge.community.zone}") String zone) {
        this.events = events;
        this.reviews = reviews;
        this.works = works;
        this.projects = projects;
        this.publisher = publisher;
        this.zone = ZoneId.of(zone);
    }

    /** 프로젝트 작업 기록. 이미 게시한 프로젝트면 작품 그래프에도 이어집니다. */
    @Transactional
    public ActivityEvent recordProject(Project project, ActivityType type, String summary, int changedChars) {
        Long owner = project.getOwnerId();
        if (owner == null) {
            return null;
        }
        return recordFor(owner, project, type, summary, changedChars);
    }

    /** 작업을 한 사람 기준으로 남깁니다. 공동 창작자의 잔디에 집계하려면 이 메서드를 씁니다. */
    @Transactional
    public ActivityEvent recordFor(Long userId, Project project, ActivityType type, String summary, int changedChars) {
        if (userId == null) {
            return null;
        }
        Work work = works.findByProjectId(project.getId()).orElse(null);
        return save(new ActivityEvent(userId, project.getId(), work, null, type, summary, changedChars));
    }

    /** 게시 작품과 관련된 활동 (게시·Clone·공유·댓글 등) */
    @Transactional
    public ActivityEvent recordWork(Long userId, Long projectId, Work work, ActivityType type, String summary, int changedChars) {
        return save(new ActivityEvent(userId, projectId, work, null, type, summary, changedChars));
    }

    /** 라운지 게시글과 관련된 활동 */
    @Transactional
    public void recordPost(Long userId, Post post, ActivityType type, String summary) {
        save(new ActivityEvent(userId, null, null, post, type, summary, 0));
    }

    /** 활동 기록 없이 업적만 다시 계산합니다 (추천·Clone을 받았을 때). */
    public void touchAchievements(Long userId) {
        publisher.publishEvent(new ActivityRecorded(userId));
    }

    /** 기록하고 AchievementService에 신호를 보냅니다. */
    private ActivityEvent save(ActivityEvent event) {
        ActivityEvent saved = events.save(event);
        publisher.publishEvent(new ActivityRecorded(saved.getUserId()));
        return saved;
    }

    /** 앞뒤 본문. 공개 목록에는 내려가지 않고 비교 화면에서만 읽습니다. */
    @Transactional
    public void remember(ActivityEvent event, String before, String after) {
        if (event == null || event.getId() == null) {
            return;
        }
        String left = clip(before);
        String right = clip(after);
        if (left == null && right == null) {
            return;
        }
        reviews.save(new ActivityReview(event.getId(), left, right));
    }

    /** 작업 한 건의 앞뒤 본문. 다른 프로젝트의 기록이면 404입니다. */
    public ReviewView review(Long projectId, Long eventId) {
        ActivityEvent event = events.findById(Objects.requireNonNull(eventId))
                .orElseThrow(() -> new NotFoundException("작업 기록을 찾을 수 없습니다."));
        if (!Objects.equals(projectId, event.getProjectId())) {
            throw new NotFoundException("작업 기록을 찾을 수 없습니다.");
        }
        ActivityReview review = reviews.findById(eventId).orElse(null);
        return new ReviewView(event.getId(), event.getSummary(),
                review == null ? null : review.getBeforeText(),
                review == null ? null : review.getAfterText());
    }

    /** 비교용 본문은 8,000자까지만 저장합니다. */
    private static String clip(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.length() <= 8000 ? trimmed : trimmed.substring(0, 8000);
    }

    /** 프로젝트 작업 그래프 (참여자용) */
    public WorkGraph projectGraph(Long projectId) {
        return graph(events.findTop2000ByProjectIdAndTypeInOrderByCreatedAtDesc(projectId, AUTHORING),
                events.totalsByProject(projectId, AUTHORING));
    }

    /** 게시 작품의 작업 그래프 (공개) */
    public WorkGraph workGraph(Long workId) {
        return graph(events.findTop2000ByWorkIdAndTypeInOrderByCreatedAtDesc(workId, AUTHORING),
                events.totalsByWork(workId, AUTHORING));
    }

    /** 기록을 날짜별로 묶어 수동·에이전트 막대를 만듭니다. */
    private WorkGraph graph(List<ActivityEvent> list, List<ActivityEventRepository.ActorTotal> totals) {
        ActorShare manual = share(totals, ActivityType.Actor.MANUAL);
        ActorShare agent = share(totals, ActivityType.Actor.AGENT);
        Map<String, List<ActivityEvent>> byDay = list.stream()
                .collect(Collectors.groupingBy(e -> day(e.getCreatedAt()), TreeMap::new, Collectors.toList()));
        List<GraphDay> days = byDay.entrySet().stream().map(entry -> {
            int m = 0;
            int a = 0;
            long mc = 0;
            long ac = 0;
            for (ActivityEvent e : entry.getValue()) {
                if (e.getActor() == ActivityType.Actor.AGENT) {
                    a++;
                    ac += e.getChangedChars();
                } else {
                    m++;
                    mc += e.getChangedChars();
                }
            }
            return new GraphDay(entry.getKey(), m, a, mc, ac);
        }).toList();
        return new WorkGraph(manual, agent, days, list.stream().map(e -> entry(e, false, Map.of())).toList());
    }

    /** 합계 목록에서 한쪽 값을 꺼냅니다. 기록이 없으면 0입니다. */
    private static ActorShare share(List<ActivityEventRepository.ActorTotal> totals, ActivityType.Actor actor) {
        return totals.stream().filter(t -> t.getActor() == actor).findFirst()
                .map(t -> new ActorShare(t.getEvents(), t.getChars()))
                .orElse(new ActorShare(0, 0));
    }

    /** 최근 53주 활동 잔디. 활동이 많은 날일수록 level이 높습니다 (1~2건, 3~5건, 6~10건, 11건 이상). */
    public Contributions contributions(Long userId) {
        LocalDate today = LocalDate.now(zone);
        LocalDate from = today.minusWeeks(WEEKS - 1L).minusDays(today.getDayOfWeek().getValue() % 7L);
        List<ContributionDay> days = events.dailyCounts(userId, zone.getId(), from.atStartOfDay(zone).toInstant(),
                        today.plusDays(1).atStartOfDay(zone).toInstant()).stream()
                .map(d -> new ContributionDay(d.getDay(), (int) d.getCnt(), level(d.getCnt())))
                .toList();
        long total = days.stream().mapToLong(d -> d.count()).sum();
        Streaks streaks = streaks(userId);
        return new Contributions(from.toString(), today.toString(), total, streaks.current(), streaks.longest(), days);
    }

    /** 하루 활동 수를 잔디 색 단계(0~4)로 바꿉니다. */
    static int level(long count) {
        if (count == 0) {
            return 0;
        }
        if (count <= 2) {
            return 1;
        }
        if (count <= 5) {
            return 2;
        }
        return count <= 10 ? 3 : 4;
    }

    public record Streaks(int current, int longest, int activeDays) {
    }

    /** 연속 활동일. 오늘 활동이 없어도 어제까지 이어졌으면 현재 기록으로 봅니다. */
    public Streaks streaks(Long userId) {
        List<LocalDate> days = events.allDays(userId, zone.getId()).stream().map(d -> LocalDate.parse(d.getDay())).toList();
        int longest = 0;
        int run = 0;
        LocalDate previous = null;
        for (LocalDate d : days) {
            run = previous != null && previous.plusDays(1).equals(d) ? run + 1 : 1;
            longest = Math.max(longest, run);
            previous = d;
        }
        LocalDate today = LocalDate.now(zone);
        boolean alive = previous != null && !previous.isBefore(today.minusDays(1));
        return new Streaks(alive ? run : 0, longest, days.size());
    }

    /**
     * 활동 내역. date(yyyy-MM-dd)를 주면 그날만 봅니다.
     * self는 본인이 보는지 여부이며, 본인일 때만 프로젝트 정보를 붙입니다.
     */
    public PageResponse<ActivityEntry> feed(Long userId, boolean self, String date, int page, int size) {
        Instant from = Instant.EPOCH;
        Instant to = Instant.now().plusSeconds(60);
        if (date != null && !date.isBlank()) {
            LocalDate d;
            try {
                d = LocalDate.parse(date);
            } catch (DateTimeParseException e) {
                throw new InvalidStateException("날짜 형식은 yyyy-MM-dd입니다.");
            }
            from = d.atStartOfDay(zone).toInstant();
            to = d.plusDays(1).atStartOfDay(zone).toInstant();
        }
        Page<ActivityEvent> result = events.feed(userId, self, from, to, PageRequest.of(page, size));
        Map<Long, Project> owned = self
                ? projects.findAllById(result.stream().map(e -> e.getProjectId()).filter(Objects::nonNull)
                        .collect(Collectors.toSet())).stream()
                        .collect(Collectors.toMap(p -> p.getId(), Function.identity()))
                : Map.of();
        return new PageResponse<>(result.stream().map(e -> entry(e, self, owned)).toList(),
                result.getTotalElements(), page, size);
    }

    /** 볼 수 없는 작품과 프로젝트의 정보를 가리고 응답으로 바꿉니다. */
    private ActivityEntry entry(ActivityEvent e, boolean self, Map<Long, Project> owned) {
        Work w = e.getWork();
        Post p = e.getPost();
        Project project = self && e.getProjectId() != null ? owned.get(e.getProjectId()) : null;
        Work shown = w != null && (self || w.getVisibility() != Work.Visibility.PRIVATE) ? w : null;
        return new ActivityEntry(e.getId(), e.getType(), e.getActor(), e.getSummary(), e.getChangedChars(), e.getCreatedAt(),
                day(e.getCreatedAt()), shown == null ? null : shown.getId(), shown == null ? null : shown.getTitle(),
                p == null ? null : p.getId(), p == null ? null : p.getTitle(),
                project == null ? null : project.getId(), project == null ? null : project.getTitle());
    }

    /** 설정한 시간대(COMMUNITY_ZONE)의 날짜 */
    private String day(Instant at) {
        return at.atZone(zone).toLocalDate().toString();
    }

    /** 두 글의 앞뒤 공통 부분을 뺀 변경 글자 수. 글자 수 비율 표시에만 쓰는 근사값입니다. */
    public static int changedChars(String before, String after) {
        String a = before == null ? "" : before;
        String b = after == null ? "" : after;
        int prefix = 0;
        int max = Math.min(a.length(), b.length());
        while (prefix < max && a.charAt(prefix) == b.charAt(prefix)) {
            prefix++;
        }
        int suffix = 0;
        while (suffix < max - prefix && a.charAt(a.length() - 1 - suffix) == b.charAt(b.length() - 1 - suffix)) {
            suffix++;
        }
        return Math.max(a.length(), b.length()) - prefix - suffix;
    }

    public static int length(String text) {
        return text == null ? 0 : text.length();
    }

    /**
     * 게시 전 기록을 작품에 잇습니다.
     * 호출: WorkService.publish
     */
    @Transactional
    public void attach(Long projectId, Long workId) {
        events.attachToWork(projectId, workId);
    }
}
