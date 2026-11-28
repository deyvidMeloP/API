package com.Kabum.Kabum.Configuration;

import java.net.URI;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ApiCorsConfiguration implements WebMvcConfigurer {
    private final String[] allowedOrigins;

    public ApiCorsConfiguration(@Value("${kabum.cors.allowed-origins:${KABUM_CORS_ALLOWED_ORIGINS:https://deyvidmelop.github.io}}") String origins) {
        allowedOrigins = Arrays.stream(origins.split(",")).map(String::trim).map(origin -> {
            URI uri = URI.create(origin);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null
                || uri.getRawUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))) {
                throw new IllegalArgumentException("Configure origens CORS HTTP explícitas, sem caminhos ou curingas");
            }
            return uri.getScheme() + "://" + uri.getRawAuthority();
        }).distinct().toArray(String[]::new);
        if (allowedOrigins.length == 0) {
            throw new IllegalArgumentException("Configure ao menos uma origem CORS");
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins(allowedOrigins).allowedMethods("GET", "POST")
            .allowedHeaders("Content-Type").allowCredentials(false).maxAge(600);
    }
}
