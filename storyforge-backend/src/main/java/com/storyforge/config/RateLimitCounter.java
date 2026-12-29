package com.storyforge.config;

/**
 * 1분 고정 창에서 한 번 통과시킬지 판단합니다.
 * 구현: JdbcRateLimitCounter(운영), MemoryRateLimitCounter(단위 테스트). 사용: RateLimitFilter
 */
public interface RateLimitCounter {

    /** 한도 안이면 true, 넘었으면 false입니다. */
    boolean tryAcquire(String key, int limit, long nowMillis);
}
