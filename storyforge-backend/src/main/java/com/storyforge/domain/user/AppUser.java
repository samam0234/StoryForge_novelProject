package com.storyforge.domain.user;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * 사용자 계정: 로그인 정보, 프로필, 정지 상태, 약관 동의.
 * 연결: 가입·로그인은 AuthService, 프로필은 ProfileService, 정지는 ModerationService·ConsoleService, 메일 인증은 AccountMailService
 */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    private Instant emailVerifiedAt;

    /** 비밀번호를 바꿀 때 오르는 번호. JWT(cv)·갱신 토큰·메일 토큰이 이 값과 다르면 무효입니다. */
    @Column(nullable = false)
    private long credentialVersion;

    @Version
    private long rowVersion;

    @Column(nullable = false)
    private String displayName;

    private String bio;

    private String website;

    private String avatarColor;

    private Instant suspendedAt;

    private String suspendedReason;

    @SuppressWarnings("unused") // 언제 동의했는지 남기는 기록. 판단에는 약관 버전을 씁니다.
    private Instant termsAcceptedAt;

    private String termsVersion;

    @Column(nullable = false)
    private Instant createdAt;

    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, String displayName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.createdAt = Instant.now();
    }

    public void updateProfile(String displayName, String bio, String website, String avatarColor) {
        this.displayName = displayName;
        this.bio = bio;
        this.website = website;
        this.avatarColor = avatarColor;
    }

    /** 계정 정지. 쓰기 차단은 AccountGuardInterceptor가 합니다. */
    public void suspend(String reason) {
        this.suspendedAt = Instant.now();
        this.suspendedReason = reason;
    }

    public void unsuspend() {
        this.suspendedAt = null;
        this.suspendedReason = null;
    }

    public void acceptTerms(String version) {
        this.termsAcceptedAt = Instant.now();
        this.termsVersion = version;
    }

    /** 해시를 바꾸고 버전을 올려 이전 토큰을 모두 무효로 만듭니다. */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.credentialVersion++;
    }

    public void verifyEmail() { this.emailVerifiedAt = Instant.now(); }
    public boolean isEmailVerified() { return emailVerifiedAt != null; }
    public long getCredentialVersion() { return credentialVersion; }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public boolean isSuspended() { return suspendedAt != null; }
    public String getSuspendedReason() { return suspendedReason; }
    public String getTermsVersion() { return termsVersion; }
    public String getBio() { return bio; }
    public String getWebsite() { return website; }
    public String getAvatarColor() { return avatarColor; }
    public Instant getCreatedAt() { return createdAt; }
}
