package com.storyforge.exception;

/**
 * 현재 파이프라인 상태에서 허용되지 않는 요청
 * 상태뿐 아니라 규칙 위반(중복 가입, 자기 추천 등)에도 쓰며, GlobalExceptionHandler가 409로 바꿉니다.
 */
public class InvalidStateException extends RuntimeException {
    @java.io.Serial
    private static final long serialVersionUID = 1L;

    public InvalidStateException(String message) {
        super(message);
    }
}
