package com.storyforge.exception;

/**
 * 권한이 없거나 이용이 정지된 경우 (403)
 * 발생: AuthService·RefreshTokenService·AccountGuardInterceptor(정지), AccountPolicy.requireAdmin(관리자 아님)
 */
public class ForbiddenException extends RuntimeException {
    @java.io.Serial
    private static final long serialVersionUID = 1L;

    public ForbiddenException(String message) {
        super(message);
    }
}
