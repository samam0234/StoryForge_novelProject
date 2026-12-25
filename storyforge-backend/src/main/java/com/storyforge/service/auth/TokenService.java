package com.storyforge.service.auth;

import com.storyforge.config.JwtProperties;
import com.storyforge.domain.user.AppUser;
import com.storyforge.domain.user.AuthDtos.AuthResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * HS256 액세스 토큰 발급. subject는 사용자 ID입니다.
 * 연결: AuthService → 이 클래스 → JwtConfig.jwtEncoder(액세스 토큰), RefreshTokenService(갱신 토큰)
 */
@Service
public class TokenService {

    private final AccountPolicy policy;
    private final RefreshTokenService refreshTokens;

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public TokenService(JwtEncoder encoder, JwtProperties properties, AccountPolicy policy, RefreshTokenService refreshTokens) {
        this.policy = policy;
        this.encoder = encoder;
        this.properties = properties;
        this.refreshTokens = refreshTokens;
    }

    /** 토큰 한 쌍을 만듭니다. cv는 JwtConfig.jwtDecoder가 요청마다 DB와 비교합니다. */
    public AuthResponse issue(AppUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.ttl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("storyforge")
                .subject(String.valueOf(user.getId()))
                .claim("cv", user.getCredentialVersion())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        RefreshTokenService.Issued refresh = refreshTokens.create(user);
        return new AuthResponse(token, "Bearer", expiresAt, policy.view(user), refresh.token(), refresh.expiresAt());
    }
}
