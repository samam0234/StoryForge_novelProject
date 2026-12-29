package com.storyforge.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 서비스가 던진 예외를 HTTP 상태와 ProblemDetail(JSON)로 바꿉니다. 프론트는 detail 문구를 그대로 보여 줍니다.
 * 필터에서 난 401·429는 여기를 거치지 않고 SecurityConfig와 RateLimitFilter가 같은 형식으로 답합니다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 404: 없는 자원, 또는 볼 권한이 없어 숨긴 자원 */
    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** 401: 로그인 실패, 갱신 토큰 만료 */
    @ExceptionHandler(AuthenticationFailedException.class)
    public ProblemDetail authenticationFailed(AuthenticationFailedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    /** 403: 정지된 계정, 관리자 전용 */
    @ExceptionHandler(ForbiddenException.class)
    public ProblemDetail forbidden(ForbiddenException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /** 409: 지금 상태에서 할 수 없는 요청 */
    @ExceptionHandler(InvalidStateException.class)
    public ProblemDetail invalidState(InvalidStateException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** 같은 프로젝트에 동시 요청이 들어와 먼저 처리된 쪽이 상태를 바꾼 경우 */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail concurrentUpdate(OptimisticLockingFailureException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "다른 요청이 먼저 처리되었습니다. 다시 시도해 주세요.");
    }

    /** 동시에 같은 값을 만든 경우 (예: 프로젝트 하나를 두 번 게시) */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflict(DataIntegrityViolationException e) {
        log.warn("data integrity violation", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "다른 요청과 충돌했습니다. 다시 시도해 주세요.");
    }

    /** 502: FastAPI 장애. 자세한 원인은 로그에만 남깁니다. */
    @ExceptionHandler(AiServiceException.class)
    public ProblemDetail aiService(AiServiceException e) {
        log.warn("AI service error", e);
        // 내부 주소는 외부 응답에 노출하지 않습니다.
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "AI 서비스가 응답하지 않습니다. 잠시 후 다시 시도해 주세요.");
    }

    /** 400: 요청 본문의 Bean Validation 실패를 필드별로 모아 알립니다. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .reduce((a, b) -> a + ", " + b)
                .orElse("요청 값이 올바르지 않습니다.");
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
    }
}
