package com.storyforge.controller;

import com.storyforge.service.auth.AccountMailService;
import com.storyforge.service.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/**
 * 이메일 인증과 비밀번호 재설정 메일 API.
 * 연결: 프론트 account-mail.page.ts, auth.service.ts → 이 컨트롤러 → AccountMailService → SMTP, account_mail_token 테이블
 */
@RestController
@RequestMapping("/api/v1/auth/mail")
public class AccountMailController {
    private final AccountMailService service;
    private final CurrentUser currentUser;
    public AccountMailController(AccountMailService service, CurrentUser currentUser) {
        this.service = service; this.currentUser = currentUser;
    }
    public record EmailRequest(@NotBlank @Email @Size(max=254) String email) { }
    // 토큰은 32바이트 난수의 Base64URL 43자입니다. toString은 로그에 토큰이 남지 않게 가립니다.
    public record TokenRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String token) {
        @Override public String toString() { return "TokenRequest[redacted]"; }
    }
    public record ResetRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,
                               @NotBlank @Size(min=8,max=72) String password) {
        @Override public String toString() { return "ResetRequest[redacted]"; }
    }
    /** 메일 기능이 켜져 있는지. 프론트가 메뉴를 보일지 정합니다. */
    @GetMapping("/status")
    public Map<String, Boolean> status() { return Map.of("enabled", service.enabled()); }
    /** 재설정 메일 요청. 계정이 없어도 같은 문구로 답해 가입 여부를 숨깁니다. */
    @PostMapping("/reset-request")
    public Map<String, String> request(@Valid @RequestBody EmailRequest body) {
        service.requestReset(body.email());
        return Map.of("message", "가입된 사용 가능한 계정이라면 메일을 보냈습니다. 잠시 후 메일함을 확인하세요.");
    }
    /** 로그인한 사용자의 인증 메일 (재)발송 */
    @PostMapping("/verify-request")
    public Map<String, String> verifyRequest() {
        service.requestVerification(currentUser.id());
        return Map.of("message", "인증 메일을 요청했습니다. 재발송은 1분 뒤 가능합니다.");
    }
    /** 메일 링크의 토큰으로 이메일 인증 완료 */
    @PostMapping("/verify")
    public void verify(@Valid @RequestBody TokenRequest body) { service.consume(body.token(), "verify", null); }
    /** 메일 링크의 토큰으로 새 비밀번호 저장 */
    @PostMapping("/reset")
    public void reset(@Valid @RequestBody ResetRequest body) { service.consume(body.token(), "reset", body.password()); }
}
