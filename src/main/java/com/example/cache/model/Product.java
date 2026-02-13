package com.example.cache.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 📦 Product Entity
 *
 * This is our domain object — it gets stored in:
 *   1. H2 Database (persisted, source of truth)
 *   2. Redis Cache (fast temporary copy)
 *
 * IMPORTANT: Must implement Serializable for caching to work.
 * When Spring caches this object in Redis, it serializes it
 * (converts to bytes/JSON). Without Serializable, this would fail.
 *
 * With our JSON serializer setup, the stored Redis value looks like:
 * {
 *   "@class": "com.example.cache.model.Product",
 *   "id": 1,
 *   "name": "Gaming Laptop",
 *   "category": "ELECTRONICS",
 *   "price": 1299.99,
 *   "stockQuantity": 50,
 *   "createdAt": "2024-01-15T10:30:00"
 * }
 */
@Entity
@Table(name = "products")
@Data                   // Generates getters, setters, toString, equals, hashCode
@Builder                // Enables builder pattern: Product.builder().name("x").build()
@NoArgsConstructor      // Required by JPA
@AllArgsConstructor     // Used by @Builder
public class Product implements Serializable {

    // Required for Serializable — helps with version checking during deserialization
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Product name is required")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "Category is required")
    @Column(nullable = false)
    private String category;

    @Positive(message = "Price must be positive")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "stock_quantity", nullable = false)
    private Integer stockQuantity;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
