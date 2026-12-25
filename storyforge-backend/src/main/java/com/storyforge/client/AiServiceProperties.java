package com.storyforge.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** FastAPI 접속 설정 (application.yml의 storyforge.ai). AiServiceClient, AiLiveClient, WebClientConfig가 씁니다. */
@ConfigurationProperties(prefix = "storyforge.ai")
public record AiServiceProperties(String baseUrl, Duration timeout) {
}
