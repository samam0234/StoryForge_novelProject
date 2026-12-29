package com.storyforge.domain.moderation;

import com.storyforge.domain.community.CommunityDtos.UserSummary;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** 신고·처리 API의 요청·응답. 사용: ModerationController, ModerationService, ConsoleService */
public final class ModerationDtos {

    private ModerationDtos() {
    }

    /** 관리자 조치: 숨김, 복원, 기각, 계정 정지, 정지 해제 */
    public enum Action { HIDE, RESTORE, DISMISS, SUSPEND, UNSUSPEND }

    public record ReportRequest(@NotNull ContentReport.TargetType targetType, @NotNull Long targetId,
                                @NotNull ContentReport.Reason reason, @Size(max = 500) String detail) {
    }

    public record ReportReceipt(Long id, ContentReport.Status status) {
    }

    /** 관리자가 판단할 때 보는 대상 정보. 링크는 앱 안 경로입니다. */
    public record TargetView(String title, String excerpt, String link, UserSummary author, boolean hidden,
                             boolean authorSuspended, boolean exists) {
    }

    /** 관리자 신고 목록 한 줄. openReports는 같은 대상의 대기 신고 수입니다. */
    public record ReportView(Long id, ContentReport.TargetType targetType, Long targetId, ContentReport.Reason reason,
                             String detail, ContentReport.Status status, UserSummary reporter, long openReports,
                             TargetView target, String resolutionNote, Instant createdAt, Instant resolvedAt) {
    }

    public record DecideRequest(@NotNull Action action, @Size(max = 300) String note) {
    }

    /** 외부 언어 모델로 원고가 나가는지. notice는 external일 때만 있습니다. */
    public record LlmNotice(String provider, boolean external, String notice) {
    }
}
