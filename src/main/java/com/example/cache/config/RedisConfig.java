package com.example.cache.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 🔧 Redis Cache Configuration
 *
 * This is where we configure HOW data is stored in Redis:
 *  - Serialization format (we use JSON so data is human-readable in Redis)
 *  - TTL (Time To Live) per cache — different data can expire at different rates
 *  - Key naming strategy
 *
 * ─────────────────────────────────────────────────────────────────
 * 📦 SERIALIZATION explained:
 *
 * When Spring stores an object in Redis, it must convert it to bytes.
 * By default it uses Java serialization (binary, not human-readable).
 * We override this to use JSON so you can inspect cached values easily
 * with: redis-cli GET "products::1"
 * ─────────────────────────────────────────────────────────────────
 */
@Configuration
public class RedisConfig {

    // ─────────────────────────────────────────────────────────────
    // STEP 1: Configure ObjectMapper for JSON serialization
    // ─────────────────────────────────────────────────────────────
    @Bean
    public ObjectMapper redisObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();

        // Support Java 8 date/time types (LocalDateTime, etc.)
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // IMPORTANT: Store type information in JSON so deserialization knows
        // which class to instantiate. Stored as "@class" field in the JSON.
        mapper.activateDefaultTyping(
            LaissezFaireSubTypeValidator.instance,
            ObjectMapper.DefaultTyping.NON_FINAL,
            JsonTypeInfo.As.PROPERTY
        );

        return mapper;
    }

    // ─────────────────────────────────────────────────────────────
    // STEP 2: Configure RedisTemplate (for manual cache operations)
    // ─────────────────────────────────────────────────────────────
    @Bean
    public RedisTemplate<String, Object> redisTemplate(
            RedisConnectionFactory connectionFactory,
            ObjectMapper redisObjectMapper) {

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // Key stored as plain String: e.g., "products::1"
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());

        // Value stored as JSON: e.g., {"@class":"...Product","id":1,"name":"Laptop",...}
        GenericJackson2JsonRedisSerializer jsonSerializer =
            new GenericJackson2JsonRedisSerializer(redisObjectMapper);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }

    // ─────────────────────────────────────────────────────────────
    // STEP 3: Configure CacheManager with per-cache TTL settings
    // ─────────────────────────────────────────────────────────────
    @Bean
    public CacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            ObjectMapper redisObjectMapper) {

        // --- Default configuration (used for any cache not listed below) ---
        GenericJackson2JsonRedisSerializer jsonSerializer =
            new GenericJackson2JsonRedisSerializer(redisObjectMapper);

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
            .defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(10))           // Default: expire after 10 min
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair
                    .fromSerializer(new StringRedisSerializer())
            )
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair
                    .fromSerializer(jsonSerializer)
            )
            .disableCachingNullValues();  // Don't store nulls in cache

        // --- Per-cache custom TTL configurations ---
        // Different data has different freshness requirements!
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();

        // Cache name: "products" — individual product by ID (longer TTL, data rarely changes)
        cacheConfigurations.put("products",
            defaultConfig.entryTtl(Duration.ofMinutes(30)));

        // Cache name: "productList" — all products list (shorter TTL, changes often)
        cacheConfigurations.put("productList",
            defaultConfig.entryTtl(Duration.ofMinutes(5)));

        // Cache name: "productsByCategory" — medium TTL
        cacheConfigurations.put("productsByCategory",
            defaultConfig.entryTtl(Duration.ofMinutes(15)));

        // Cache name: "productCount" — very short TTL (count changes frequently)
        cacheConfigurations.put("productCount",
            defaultConfig.entryTtl(Duration.ofSeconds(30)));

        return RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(defaultConfig)
            .withInitialCacheConfigurations(cacheConfigurations)
            .build();
    }
}
