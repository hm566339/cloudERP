package com.mark2.hrms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private static final List<String> DEFAULT_ORIGINS = List.of(
            "http://localhost:3000",
            "http://localhost:3001",
            "http://localhost:4173",
            "http://localhost:5173",
            "https://www.mark2.in",
            "https://mark2.in"
    );

    @Value("${app.cors.allowed-origins:}")
    private String allowedOrigins;

    @Value("${frontend.url:http://localhost:4173}")
    private String frontendUrl;

    @Value("${sso.frontend:http://localhost:3001}")
    private String ssoFrontendUrl;

    private String cleanUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return null;
        }
        String trimmed = url.trim();
        if (trimmed.contains("://")) {
            int firstSlashIndex = trimmed.indexOf("/", trimmed.indexOf("://") + 3);
            if (firstSlashIndex != -1) {
                return trimmed.substring(0, firstSlashIndex);
            }
        }
        return trimmed;
    }

    private List<String> resolveAllowedOrigins() {
        Set<String> origins = new LinkedHashSet<>(DEFAULT_ORIGINS);
        if (StringUtils.hasText(allowedOrigins)) {
            Arrays.stream(allowedOrigins.split(","))
                    .map(this::cleanUrl)
                    .filter(StringUtils::hasText)
                    .forEach(origins::add);
        }
        String cleanedFrontend = cleanUrl(frontendUrl);
        if (StringUtils.hasText(cleanedFrontend)) {
            origins.add(cleanedFrontend);
        }
        String cleanedSso = cleanUrl(ssoFrontendUrl);
        if (StringUtils.hasText(cleanedSso)) {
            origins.add(cleanedSso);
        }
        return List.copyOf(origins);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(resolveAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization", "Set-Cookie", "Content-Disposition"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(resolveAllowedOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD")
                .allowedHeaders("*")
                .exposedHeaders("Authorization", "Set-Cookie", "Content-Disposition")
                .allowCredentials(true)
                .maxAge(3600L);
    }
}
