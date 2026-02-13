package com.example.cache.controller;

import com.example.cache.model.Product;
import com.example.cache.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 🌐 REST Controller — exposes all endpoints
 *
 * The controller itself has NO caching logic.
 * Caching is entirely handled in the service layer.
 *
 * API Endpoints:
 *   GET    /api/products              → getAllProducts()
 *   GET    /api/products/{id}         → getProductById()
 *   GET    /api/products/category/{c} → getProductsByCategory()
 *   GET    /api/products/search       → searchProducts()
 *   GET    /api/products/count        → getTotalProductCount()
 *   POST   /api/products              → createProduct()
 *   PUT    /api/products/{id}         → updateProduct()
 *   DELETE /api/products/{id}         → deleteProduct()
 *   DELETE /api/products/cache/clear  → clearAllCaches()
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Slf4j
public class ProductController {

    private final ProductService productService;

    // ─── READ Operations (these benefit from caching) ───────────────

    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts() {
        long start = System.currentTimeMillis();
        List<Product> products = productService.getAllProducts();
        long elapsed = System.currentTimeMillis() - start;
        log.info("⏱ getAllProducts took {}ms (cache hit = {})", elapsed, elapsed < 100);
        return ResponseEntity.ok(products);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable Long id) {
        long start = System.currentTimeMillis();
        Product product = productService.getProductById(id);
        long elapsed = System.currentTimeMillis() - start;
        log.info("⏱ getProduct({}) took {}ms (cache hit = {})", id, elapsed, elapsed < 100);
        return ResponseEntity.ok(product);
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<List<Product>> getProductsByCategory(@PathVariable String category) {
        return ResponseEntity.ok(productService.getProductsByCategory(category));
    }

    @GetMapping("/search")
    public ResponseEntity<List<Product>> searchProducts(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "10000") BigDecimal maxPrice) {
        return ResponseEntity.ok(productService.searchProducts(keyword, maxPrice));
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> getProductCount() {
        long count = productService.getTotalProductCount();
        return ResponseEntity.ok(Map.of("totalProducts", count));
    }

    // ─── WRITE Operations (these evict/update cache) ────────────────

    @PostMapping
    public ResponseEntity<Product> createProduct(@Valid @RequestBody Product product) {
        Product created = productService.createProduct(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody Product product) {
        Product updated = productService.updateProduct(id, product);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cache/clear")
    public ResponseEntity<Map<String, String>> clearAllCaches() {
        productService.clearAllCaches();
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "message", "All caches cleared. Next requests will hit the database."
        ));
    }
}
