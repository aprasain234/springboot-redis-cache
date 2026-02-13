package com.example.cache;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * 🚀 Main Application Entry Point
 *
 * @EnableCaching is the KEY annotation that activates Spring's cache infrastructure.
 * Without it, all @Cacheable / @CacheEvict / @CachePut annotations are simply ignored.
 *
 * What @EnableCaching does behind the scenes:
 *  - Registers a CacheInterceptor (AOP proxy) that intercepts method calls
 *  - Before method execution: checks if result is already in cache → returns it (CACHE HIT)
 *  - After method execution: stores result in cache for future calls (CACHE MISS + populate)
 *
 * This is all done via Spring AOP (Aspect-Oriented Programming) — you don't
 * need to write any caching logic manually in your service methods!
 */
@SpringBootApplication
@EnableCaching   // ← THIS enables the entire caching mechanism
public class CacheApplication {

    public static void main(String[] args) {
        SpringApplication.run(CacheApplication.class, args);
        System.out.println("""
            
            ╔══════════════════════════════════════════════════╗
            ║     Spring Boot Redis Cache Demo Started!        ║
            ║                                                  ║
            ║  API Base URL: http://localhost:8080/api         ║
            ║  H2 Console:   http://localhost:8080/h2-console  ║
            ║  Cache Info:   http://localhost:8080/actuator/caches ║
            ╚══════════════════════════════════════════════════╝
            """);
    }
}
