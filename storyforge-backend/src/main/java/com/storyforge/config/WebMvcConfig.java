package com.storyforge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 컨트롤러 앞에서 실행할 인터셉터 등록. 순서: 계정 상태(AccountGuard) → 프로젝트 권한(Ownership) */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final OwnershipInterceptor ownershipInterceptor;
    private final AccountGuardInterceptor accountGuard;

    public WebMvcConfig(OwnershipInterceptor ownershipInterceptor, AccountGuardInterceptor accountGuard) {
        this.accountGuard = accountGuard;
        this.ownershipInterceptor = ownershipInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(accountGuard).addPathPatterns("/api/v1/**");
        registry.addInterceptor(ownershipInterceptor).addPathPatterns("/api/v1/**");
    }
}
