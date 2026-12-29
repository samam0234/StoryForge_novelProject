package com.storyforge.domain.chapter;

/**
 * 기획서 §10: Chapter status (DRAFT/CONFIRMED)
 * DRAFT: 검토 중, CONFIRMED: 사용자 승인. 승인한 챕터만 게시·내보내기와 다음 챕터 컨텍스트에 쓰입니다.
 */
public enum ChapterStatus {
    DRAFT,
    CONFIRMED
}
