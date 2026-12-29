package com.storyforge.service.auth;

import com.storyforge.exception.AuthenticationFailedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * 요청 스레드의 인증 사용자. 비동기 스트림 안(다른 스레드)에서는 쓰지 않습니다.
 * 연결: SecurityConfig가 검증한 JWT의 subject → 사용자 ID. 컨트롤러와 인터셉터가 씁니다.
 */
@Component
public class CurrentUser {

    /** 공개 화면용: 익명이면 null입니다. */
    public Long idOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? Long.valueOf(jwt.getSubject()) : null;
    }

    /** 로그인이 필요한 곳에서 씁니다. 익명이면 401입니다. */
    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return Long.valueOf(jwt.getSubject());
        }
        throw new AuthenticationFailedException("로그인이 필요합니다.");
    }
}
