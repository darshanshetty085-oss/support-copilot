package com.supportcopilot.local;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the local test dashboard at /local-test/ in the local profile only.
 * The page files live in classpath:/static-local/, so the real profile never serves them.
 * The real profile keeps its security rules unchanged.
 */
@Configuration
@Profile("local")
public class LocalTestPageConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/local-test/**")
                .addResourceLocations("classpath:/static-local/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/local-test/index.html");
    }

    @Bean
    @Order(1)
    public SecurityFilterChain localTestPageSecurity(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/", "/local-test/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
