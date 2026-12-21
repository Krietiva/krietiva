package com.krietiva.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@SpringBootApplication
public class KrietivaBackendApplication {

    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("Starting Krietiva Backend Server...");
        System.out.println("========================================");
        SpringApplication.run(KrietivaBackendApplication.class, args);
        System.out.println("Server started successfully!");
        System.out.println("WebSocket endpoint: ws://localhost:8080/ws");
        System.out.println("========================================");
    }

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOrigins("*")
                        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                        .allowedHeaders("*")
                        .exposedHeaders("*")
                        .allowCredentials(false);
            }
        };
    }
}
