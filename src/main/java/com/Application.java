package com;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Main Spring Boot Application class.
 */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}

/**
 * A simple REST controller to provide a "Hello World" endpoint.
 */
@RestController
class HelloWorldController {

    /**
     * Responds to GET requests at the root path ("/").
     * @return A simple greeting string.
     */
    @GetMapping("/")
    public String greet() {
        return "Hello, Spring Boot in Docker!";
    }
}