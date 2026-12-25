package com.storyforge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 백엔드 시작점. 브라우저 요청은 모두 이 서버를 거치고, AI가 필요한 단계만 FastAPI(storyforge-ai)로 넘깁니다.
 * 요청 흐름: config(보안·제한·권한) → controller → service → domain(DB) / client(FastAPI)
 * ConfigurationPropertiesScan은 AiServiceProperties·JwtProperties·RateLimitProperties를, EnableScheduling은 PipelineRecovery를 켭니다.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class StoryforgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(StoryforgeApplication.class, args);
    }
}
