package com.storyforge.domain.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** 프로젝트 API의 요청·응답. 사용: ProjectController, ProjectService */
public final class ProjectDtos {

    private ProjectDtos() {
    }

    /** POST /api/v1/projects */
    public record CreateProjectRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 100) String genre,
            Project.Form form,
            @Size(max = 500) String coverUrl) {
    }

    /** PUT /api/v1/projects/{id} — 프로젝트 설정 (기획서 §9.6-5) */
    public record UpdateProjectRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 100) String genre,
            @Pattern(regexp = "gemma4:e4b|claude-opus-5-5|claude-sonnet-5-5|claude-haiku-5-5") String model,
            @Size(max = 2000) String defaultTone,
            @NotBlank @Pattern(regexp = "md|txt|docx|pdf|html|epub|odt|rtf") String exportFormat) {
    }

    /** 프로젝트 카드 정보. role은 OWNER 또는 COLLABORATOR입니다. */
    public record ProjectResponse(
            Long id, String title, String genre, ProjectStatus status,
            String model, String defaultTone, String exportFormat,
            int totalChapters, int confirmedChapters,
            Project.Form form, Long workId, Long clonedFromWorkId, String clonedFromTitle, String cloneMode,
            long manualChars, long agentChars,
            Instant createdAt, Instant updatedAt, String role, String coverUrl) {
    }

    /** GET /api/v1/projects/{id}/status 응답 */
    public record ProjectStatusResponse(
            Long projectId, ProjectStatus status,
            int totalChapters, int confirmedChapters, Integer nextChapterNumber) {
    }
}
