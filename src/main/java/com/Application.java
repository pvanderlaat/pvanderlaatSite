package com;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.Data.Database;

/**
 * Main Spring Boot Application class.
 */
@SpringBootApplication
public class Application {
    private static boolean isDev = false;

    public static void main(String[] args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("isDev")) {
                isDev = true;
            }
        }
        
        // // Call the database initialization method before running the Spring Boot application
        Database.initializeDb();

        SpringApplication.run(Application.class, args);
    }

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                if (isDev) {
                    registry.addMapping("/**").allowedOrigins("http://localhost:3000");
                }
            }
        };
    }
}