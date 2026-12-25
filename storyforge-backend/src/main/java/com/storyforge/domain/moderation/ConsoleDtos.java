package com.storyforge.domain.moderation;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 관리자 콘솔 API의 요청·응답. 사용: ConsoleController, ConsoleService */
public final class ConsoleDtos {
    private ConsoleDtos() { }

    // 콘솔 첫 화면의 요약 수치. pipeline은 상태별 프로젝트 수입니다.
    public record Overview(long users, long suspendedUsers, long projects, long works, long openReports,
                           Map<String, Long> pipeline, Instant capturedAt) { }

    // 관리자에게만 보이는 사용자 정보 (이메일 포함)
    public record UserView(Long id, String email, String displayName, boolean admin, boolean suspended,
                           String suspendedReason, Instant createdAt) { }

    public record UserDecision(boolean suspended, @NotBlank @Size(max = 300) String note) { }

    // 신고 일괄 처리 요청. 한 번에 50건까지입니다.
    public record BatchDecision(@NotEmpty @Size(max = 50) List<@NotNull @Positive Long> reportIds,
                                @NotNull ModerationDtos.Action action,
                                @NotBlank @Size(max = 300) String note) { }

    public record BatchResult(int requested, int processed) { }

    // 관리자 조치 이력 한 건 (admin_audit)
    public record AuditView(long id, long actorId, String actorName, String action, String targetType,
                            long targetId, Long reportId, String note, Instant createdAt) { }
}
