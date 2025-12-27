package com.devops.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main Spring Boot Application class.
 *
 * @SpringBootApplication combines three annotations:
 * - @Configuration: Marks this as a source of bean definitions
 * - @EnableAutoConfiguration: Tells Spring Boot to auto-configure based on classpath
 * - @ComponentScan: Scans for @Component, @Service, @Controller in this package and subpackages
 *
 * DevOps Note: This is the entry point for the application.
 * The embedded Tomcat server starts automatically on port 8080 (configurable via application.properties).
 */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        // SpringApplication.run() bootstraps the application:
        // 1. Creates ApplicationContext (Spring's IoC container)
        // 2. Starts embedded Tomcat server
        // 3. Initializes all beans and dependencies
        SpringApplication.run(Application.class, args);
    }
}
