package com.storyforge.exception;

/** 없는 자원 (404). 볼 권한이 없는 자원도 존재를 숨기려고 같은 예외를 씁니다. */
public class NotFoundException extends RuntimeException {
    @java.io.Serial
    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
