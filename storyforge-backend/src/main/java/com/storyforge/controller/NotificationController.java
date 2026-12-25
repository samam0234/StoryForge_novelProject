package com.storyforge.controller;

import com.storyforge.domain.community.CommunityDtos.PageResponse;
import com.storyforge.domain.notification.NotificationDtos.NotificationView;
import com.storyforge.domain.notification.NotificationDtos.UnreadCount;
import com.storyforge.service.auth.CurrentUser;
import com.storyforge.service.notification.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 내 알림. 다른 사람의 알림은 404입니다.
 * 연결: NotificationService. 알림은 각 서비스가 작업 중에 만들고, 여기서는 조회와 읽음 처리만 합니다.
 */
@RestController
@RequestMapping("/api/v1/me/notifications")
public class NotificationController {

    private final NotificationService notifications;
    private final CurrentUser currentUser;

    public NotificationController(NotificationService notifications, CurrentUser currentUser) {
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    /** 내 알림 목록 (최신순) */
    @GetMapping
    public PageResponse<NotificationView> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return notifications.list(currentUser.id(), page, size);
    }

    /** 읽지 않은 알림 수 */
    @GetMapping("/unread-count")
    public UnreadCount unread() {
        return notifications.unread(currentUser.id());
    }

    /** 알림 한 건 읽음 처리 */
    @PutMapping("/{notificationId}/read")
    public NotificationView read(@PathVariable Long notificationId) {
        return notifications.read(notificationId, currentUser.id());
    }

    /** 모든 알림 읽음 처리 */
    @PutMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll() {
        notifications.readAll(currentUser.id());
    }
}
