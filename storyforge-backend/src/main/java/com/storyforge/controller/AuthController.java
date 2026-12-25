package com.storyforge.controller;

import com.storyforge.domain.user.AuthDtos.AuthResponse;
import com.storyforge.domain.user.AuthDtos.LoginRequest;
import com.storyforge.domain.user.AuthDtos.LogoutRequest;
import com.storyforge.domain.user.AuthDtos.RefreshRequest;
import com.storyforge.domain.user.AuthDtos.RegisterRequest;
import com.storyforge.domain.user.AuthDtos.UserResponse;
import com.storyforge.service.auth.AuthService;
import com.storyforge.service.auth.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 가입, 로그인, 토큰 갱신, 로그아웃.
 * 연결: 프론트·콘솔의 인증 서비스 → 이 컨트롤러 → AuthService → TokenService, RefreshTokenService
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    public AuthController(AuthService authService, CurrentUser currentUser) {
        this.authService = authService;
        this.currentUser = currentUser;
    }

    /** 가입하고 바로 토큰을 발급합니다. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** 이메일·비밀번호 로그인 */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** 갱신 토큰으로 새 토큰 쌍을 받습니다. 쓴 갱신 토큰은 폐기됩니다. */
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    /** 갱신 토큰을 폐기합니다. 토큰이 없어도 오류를 내지 않습니다. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequest request) {
        if (request != null) {
            authService.logout(request.refreshToken());
        }
    }

    /** 현재 로그인한 내 정보 */
    @GetMapping("/me")
    public UserResponse me() {
        return authService.me(currentUser.id());
    }
}
