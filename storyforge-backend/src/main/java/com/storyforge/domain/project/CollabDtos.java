package com.storyforge.domain.project;

import com.storyforge.domain.community.CommunityDtos.UserSummary;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * 공동 창작 API. 응답에 이메일은 넣지 않습니다.
 * 사용: CollaborationController, CollaborationService
 */
public final class CollabDtos {

    private CollabDtos() {
    }

    public record InviteRequest(@NotBlank @Email @Size(max = 200) String email) {
    }

    /** 초대 한 건. status는 PENDING 또는 ACCEPTED입니다. */
    public record CollaboratorView(Long id, Long projectId, String projectTitle, UserSummary user,
                                   String status, Instant createdAt) {
    }

    /** 작업 커밋 요청. 오프셋은 quote 안에서 강조할 구간입니다. */
    public record CommitRequest(
            @NotBlank @Size(max = 500) String message,
            @NotNull @Pattern(regexp = "BIBLE|OUTLINE|CHAPTER") String target,
            Integer chapterNumber,
            Integer startOffset,
            Integer endOffset,
            @Size(max = 2000) String quote) {
    }

    public record CommitView(Long id, Long projectId, UserSummary author, Long parentId, String message,
                             String target, Integer chapterNumber, Integer startOffset, Integer endOffset,
                             String quote, Instant createdAt) {
    }
}
