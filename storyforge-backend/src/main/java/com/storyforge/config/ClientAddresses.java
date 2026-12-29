package com.storyforge.config;

import jakarta.servlet.http.HttpServletRequest;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 요청 제한에 쓰는 클라이언트 주소.
 * 바로 앞 연결이 신뢰 목록에 있을 때만 X-Forwarded-For를 보고, 오른쪽부터 신뢰 주소가 아닌 첫 홉을 클라이언트로 봅니다.
 * 연결: SecurityConfig가 신뢰 프록시 목록을 읽고(parse), RateLimitFilter가 주소를 구합니다(resolve).
 */
public final class ClientAddresses {

    private ClientAddresses() {
    }

    /** 쉼표로 구분한 TRUSTED_PROXIES 값을 주소 집합으로 바꿉니다. */
    public static Set<String> parse(String raw) {
        Set<String> addresses = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        for (String part : raw.split(",")) {
            String address = part.trim();
            if (!address.isEmpty()) addresses.add(address);
        }
        return Set.copyOf(addresses);
    }

    /** 요청 제한 키로 쓸 클라이언트 IP를 돌려줍니다. */
    public static String resolve(HttpServletRequest request, Set<String> trustedProxies) {
        String remote = request.getRemoteAddr() == null ? "" : request.getRemoteAddr();
        if (trustedProxies == null || trustedProxies.isEmpty() || !trustedProxies.contains(remote)) {
            return remote;
        }
        String header = request.getHeader("X-Forwarded-For");
        if (header == null || header.isBlank()) {
            return remote;
        }
        String[] hops = header.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (hop.isEmpty() || trustedProxies.contains(hop)) {
                continue;
            }
            return hop;
        }
        return remote;
    }
}
