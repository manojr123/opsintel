package com.opsintel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Cloud / same-origin: UI is served from this app — browser calls /api on same host.
        //
        // LOCAL split-dev (Vite :5173 → API :8080) — switch back when needed:
        //   registry.addMapping("/api/**")
        //       .allowedOrigins("http://localhost:5173", "http://localhost:3000")
        //       .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
        //       .allowedHeaders("*");
        //
        // Keep a permissive mapping so accidental cross-origin probes still work in demos.
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
