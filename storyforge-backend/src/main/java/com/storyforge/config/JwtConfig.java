package com.storyforge.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * JWT 서명 키, 발급기, 검증기와 비밀번호 해시기 설정.
 * 연결: 발급은 TokenService, 검증은 SecurityConfig의 리소스 서버, 비밀번호는 AuthService·ProfileService·AccountMailService
 */
@Configuration
public class JwtConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);
    private static final int MIN_SECRET_BYTES = 32;

    /** 발급기와 검증기가 함께 쓰는 HS256 키 */
    @Bean
    SecretKey jwtSecretKey(JwtProperties properties, Environment environment) {
        boolean production = environment.acceptsProfiles(Profiles.of("prod"));
        return new SecretKeySpec(keyMaterial(properties.secret(), production), "HmacSHA256");
    }

    /** 비어 있으면 개발에서만 무작위 키를 만듭니다. 운영이거나 32바이트보다 짧으면 시작하지 않습니다. */
    static byte[] keyMaterial(String secret, boolean production) {
        if (secret == null || secret.isBlank()) {
            if (production) {
                throw new IllegalStateException("운영에서는 JWT_SECRET이 필요합니다. 32바이트 이상이어야 합니다.");
            }
            byte[] generated = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(generated);
            log.warn("JWT_SECRET이 없어 무작위 키를 만들었습니다. 재시작하면 기존 토큰이 무효가 됩니다. 운영에서는 반드시 지정하세요.");
            return generated;
        }
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        return key;
    }

    /** 액세스 토큰 발급기 → TokenService.issue */
    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    /**
     * 요청마다 서명·만료·발급자를 확인하고, 토큰의 cv(자격 증명 버전)를 DB와 비교합니다.
     * 비밀번호를 바꾸면 버전이 올라가므로 이전 토큰은 바로 거부됩니다 (AppUser.changePassword).
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey, com.storyforge.domain.user.AppUserRepository users) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
                org.springframework.security.oauth2.jwt.JwtValidators.createDefaultWithIssuer("storyforge"),
                jwt -> {
                    try {
                        Number version = jwt.getClaim("cv");
                        long expected = version == null ? 0 : version.longValue();
                        if (users.findById(Long.valueOf(jwt.getSubject()))
                                .filter(u -> u.getCredentialVersion() == expected).isPresent()) {
                            return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
                        }
                    } catch (IllegalArgumentException | ClassCastException ignored) { }
                    return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                            new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
                }));
        return decoder;
    }

    /** 비밀번호 BCrypt 해시. 72바이트를 넘는 입력은 각 서비스가 먼저 거절합니다. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
