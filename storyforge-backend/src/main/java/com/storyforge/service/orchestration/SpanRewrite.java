package com.storyforge.service.orchestration;

import com.storyforge.exception.InvalidStateException;

/**
 * 인용 구간을 한 번만 바꿉니다. 나머지 원고와 승인 상태는 건드리지 않습니다.
 * 호출: PipelineOrchestrator.reviseSpan
 */
final class SpanRewrite {

    private SpanRewrite() {
    }

    /** 처음 나온 인용 구간만 바꿉니다. 비었거나 지나치게 긴 제안은 거절합니다. */
    static String replaceOnce(String content, String evidence, String replacement) {
        if (content == null || evidence == null || evidence.isBlank() || !content.contains(evidence)) {
            throw new InvalidStateException("본문에서 그 인용 구간을 찾지 못했습니다.");
        }
        String next = replacement == null ? "" : replacement.strip();
        if (next.isBlank()) {
            throw new InvalidStateException("바꿀 문장이 비어 있습니다.");
        }
        if (next.length() > Math.max(800, evidence.length() * 4)) {
            throw new InvalidStateException("수정 제안이 한 구간을 벗어났습니다.");
        }
        int at = content.indexOf(evidence);
        return content.substring(0, at) + next + content.substring(at + evidence.length());
    }
}
