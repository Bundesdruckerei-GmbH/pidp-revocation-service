/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterConfig {
    private final ApiKeysConfig apiKeysConfig;

    public FilterConfig(ApiKeysConfig apiKeysConfig) {
        this.apiKeysConfig = apiKeysConfig;
    }

    @Bean
    public FilterRegistrationBean<ApiKeyAuthFilter> apiKeyAuthFilter() {
        FilterRegistrationBean<ApiKeyAuthFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new ApiKeyAuthFilter(apiKeysConfig));
        registration.addUrlPatterns("/pid-master-token/*", "/pid-credential/*", "/wallet-status-list/*");
        return registration;
    }
}
