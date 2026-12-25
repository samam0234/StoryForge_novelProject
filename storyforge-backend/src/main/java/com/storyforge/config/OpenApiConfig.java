package com.storyforge.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI(/swagger-ui.html)에 보일 API 정보와 Bearer 인증 설정. 운영 프로필에서는 꺼집니다 (application-prod.yml). */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI storyforgeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("StoryForge API")
                        .version("v1")
                        .description("StoryForge Orchestrator 외부 API (기획서 §11)"))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
