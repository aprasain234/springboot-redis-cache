package com.example.cache.repository;

import com.example.cache.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 🗄️ Product Repository (Database Layer)
 *
 * This communicates directly with the H2 database.
 * Think of this as the "slow path" — every call here hits the real database.
 *
 * The caching layer in ProductService will intercept calls BEFORE
 * they reach this repository whenever a cache hit occurs.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // JPA derives SQL from the method name automatically
    List<Product> findByCategory(String category);

    List<Product> findByPriceLessThanEqual(BigDecimal maxPrice);

    List<Product> findByNameContainingIgnoreCase(String keyword);

    @Query("SELECT COUNT(p) FROM Product p WHERE p.category = :category")
    long countByCategory(String category);

    boolean existsByName(String name);
}
