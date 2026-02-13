package com.example.cache.service;

import com.example.cache.exception.ProductNotFoundException;
import com.example.cache.model.Product;
import com.example.cache.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * ⭐ ProductService — THE MOST IMPORTANT FILE FOR LEARNING CACHING
 *
 * This service demonstrates all 3 core caching annotations:
 *
 *   @Cacheable  — Read-through cache: check cache first, hit DB only on miss
 *   @CachePut   — Always execute method AND update the cache with the new result
 *   @CacheEvict — Remove entry (or all entries) from cache
 *
 * ═══════════════════════════════════════════════════════════
 * HOW SPRING CACHE WORKS (AOP Proxy Pattern):
 * ═══════════════════════════════════════════════════════════
 *
 *  Without cache:  Controller → Service → Repository → DB
 *
 *  With cache:     Controller → [Cache Proxy] → Service → Repository → DB
 *                                    ↓
 *                              (intercepts call,
 *                               checks Redis first)
 *
 * Spring wraps your service in a dynamic proxy at startup.
 * When a cached method is called, the proxy:
 *   1. Builds the cache key (e.g., "products::1" for id=1)
 *   2. Checks Redis for that key
 *   3a. CACHE HIT  → returns the cached value immediately (DB NOT called!)
 *   3b. CACHE MISS → calls the real method, stores result in Redis, returns it
 *
 * ═══════════════════════════════════════════════════════════
 * IMPORTANT LIMITATION — Self-invocation does NOT work:
 * ═══════════════════════════════════════════════════════════
 * If method A() in THIS class calls method B() in THIS class,
 * the cache proxy is BYPASSED because you're calling the internal
 * object, not the proxy. Always call cached methods from OTHER beans!
 * ═══════════════════════════════════════════════════════════
 */
@Service
@RequiredArgsConstructor  // Lombok: generates constructor for all final fields
@Slf4j                    // Lombok: generates log variable
public class ProductService {

    private final ProductRepository productRepository;


    // ═══════════════════════════════════════════════════════════════
    // ① @Cacheable — The most common annotation
    //
    // "Check cache first. If found, return it. If not, run method
    //  and store the result in cache."
    //
    // FLOW:
    //   1st call: Cache MISS → runs method → hits DB → stores result → returns
    //   2nd call: Cache HIT  → returns from Redis → DB never touched! ✅
    //
    // Cache key: "products::1" (cacheName + "::" + key expression result)
    // ═══════════════════════════════════════════════════════════════
    @Cacheable(
        value = "products",       // Cache name (matches our TTL config = 30 min)
        key = "#id"               // SpEL expression: use the 'id' parameter as cache key
    )
    public Product getProductById(Long id) {
        log.debug("🔍 CACHE MISS — Fetching product {} from DATABASE", id);

        // Simulate a slow DB query (e.g., complex joins, remote DB)
        simulateSlowOperation(500);

        return productRepository.findById(id)
            .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));
    }


    // ═══════════════════════════════════════════════════════════════
    // ② @Cacheable with condition and unless
    //
    // condition: evaluated BEFORE method runs — if false, caching skipped entirely
    // unless:    evaluated AFTER method runs  — if true, result is NOT cached
    //
    // Example: Only cache products with stock > 0, don't cache "free" products
    // ═══════════════════════════════════════════════════════════════
    @Cacheable(
        value = "productsByCategory",
        key = "#category.toUpperCase()",          // Normalize key to uppercase
        condition = "#category != null",           // Only cache if category is not null
        unless = "#result.isEmpty()"              // Don't cache empty results
    )
    public List<Product> getProductsByCategory(String category) {
        log.debug("🔍 CACHE MISS — Fetching products for category '{}' from DB", category);
        simulateSlowOperation(300);
        return productRepository.findByCategory(category.toUpperCase());
    }


    // ═══════════════════════════════════════════════════════════════
    // ③ @Cacheable for the full product list
    //
    // Key: simple string literal (not from parameter, we want ONE entry for all)
    // ═══════════════════════════════════════════════════════════════
    @Cacheable(
        value = "productList",
        key = "'all'"    // Literal key — always "productList::all"
    )
    public List<Product> getAllProducts() {
        log.debug("🔍 CACHE MISS — Fetching ALL products from DATABASE");
        simulateSlowOperation(800);  // Expensive query!
        return productRepository.findAll();
    }


    // ═══════════════════════════════════════════════════════════════
    // ④ @CachePut — Always update
    //
    // Unlike @Cacheable which skips method if cache hit,
    // @CachePut ALWAYS runs the method AND updates the cache.
    //
    // Use this for: CREATE and UPDATE operations
    //
    // Why not use @Cacheable for creates?
    //   → @Cacheable would return the cached value without actually creating!
    //   → @CachePut guarantees execution AND keeps cache fresh
    //
    // After create: "products::5" = {id:5, name:"new product",...}
    // ═══════════════════════════════════════════════════════════════
    @CachePut(
        value = "products",
        key = "#result.id"   // SpEL: use the RETURNED object's id as key
    )
    @CacheEvict(
        value = {"productList", "productsByCategory", "productCount"},
        allEntries = true     // Nuke entire list caches since a new item was added
    )
    @Transactional
    public Product createProduct(Product product) {
        log.debug("💾 Creating product: {}", product.getName());

        if (productRepository.existsByName(product.getName())) {
            throw new IllegalArgumentException(
                "Product with name '" + product.getName() + "' already exists"
            );
        }

        Product saved = productRepository.save(product);
        log.debug("✅ Product created with id={}, added to cache 'products::{}'",
            saved.getId(), saved.getId());
        return saved;
    }


    // ═══════════════════════════════════════════════════════════════
    // ⑤ @CachePut for updates — always re-run AND update cache
    //
    // After this runs, the cache key "products::id" will hold
    // the UPDATED product, so the next GET returns fresh data.
    //
    // Also evicts the list caches since the list is now stale.
    // ═══════════════════════════════════════════════════════════════
    @CachePut(
        value = "products",
        key = "#id"
    )
    @CacheEvict(
        value = {"productList", "productsByCategory"},
        allEntries = true
    )
    @Transactional
    public Product updateProduct(Long id, Product updatedProduct) {
        log.debug("✏️ Updating product id={}", id);

        Product existing = productRepository.findById(id)
            .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));

        existing.setName(updatedProduct.getName());
        existing.setCategory(updatedProduct.getCategory());
        existing.setPrice(updatedProduct.getPrice());
        existing.setStockQuantity(updatedProduct.getStockQuantity());
        existing.setDescription(updatedProduct.getDescription());

        Product saved = productRepository.save(existing);
        log.debug("✅ Product id={} updated and cache 'products::{}' refreshed", id, id);
        return saved;
    }


    // ═══════════════════════════════════════════════════════════════
    // ⑥ @CacheEvict — Remove from cache
    //
    // When a product is deleted, we MUST remove it from cache.
    // Otherwise: user requests deleted product → cache HIT → returns
    // ghost data that no longer exists in the DB! (Cache poisoning 🐛)
    //
    // allEntries = false: only removes "products::id"  (targeted eviction)
    // allEntries = true:  removes ALL keys in that cache (bulk eviction)
    //
    // beforeInvocation = false (default): evicts AFTER method runs successfully
    // beforeInvocation = true:            evicts BEFORE (even if method fails)
    // ═══════════════════════════════════════════════════════════════
    @Caching(evict = {
        // Remove the specific product entry
        @CacheEvict(value = "products", key = "#id"),
        // Nuke all list-based caches since they included this product
        @CacheEvict(value = "productList", allEntries = true),
        @CacheEvict(value = "productsByCategory", allEntries = true),
        @CacheEvict(value = "productCount", allEntries = true)
    })
    @Transactional
    public void deleteProduct(Long id) {
        log.debug("🗑️ Deleting product id={} and evicting from cache", id);

        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException("Product not found: " + id);
        }

        productRepository.deleteById(id);
        log.debug("✅ Product id={} deleted. Cache entries evicted.", id);
    }


    // ═══════════════════════════════════════════════════════════════
    // ⑦ Conditional caching — cache only expensive results
    //
    // Here we simulate caching search results only when the result
    // set is large enough to be worth caching (> 2 items).
    //
    // Custom key: combine both parameters into a compound key
    // ═══════════════════════════════════════════════════════════════
    @Cacheable(
        value = "productList",
        key = "'search:' + #keyword.toLowerCase() + ':max:' + #maxPrice",
        unless = "#result.size() <= 2"  // Don't cache tiny result sets
    )
    public List<Product> searchProducts(String keyword, BigDecimal maxPrice) {
        log.debug("🔍 CACHE MISS — Searching products: keyword='{}', maxPrice={}", keyword, maxPrice);
        simulateSlowOperation(400);

        List<Product> byKeyword = productRepository.findByNameContainingIgnoreCase(keyword);
        return byKeyword.stream()
            .filter(p -> p.getPrice().compareTo(maxPrice) <= 0)
            .toList();
    }


    // ═══════════════════════════════════════════════════════════════
    // ⑧ Caching a simple count (very cheap to cache, very expensive to recompute)
    // ═══════════════════════════════════════════════════════════════
    @Cacheable(
        value = "productCount",
        key = "'total'"
    )
    public long getTotalProductCount() {
        log.debug("🔍 CACHE MISS — Counting products from DB");
        return productRepository.count();
    }


    // ═══════════════════════════════════════════════════════════════
    // ⑨ @CacheEvict with allEntries = true — NUCLEAR OPTION 💣
    //
    // Clears the ENTIRE cache. Use sparingly — typically after bulk operations.
    // ═══════════════════════════════════════════════════════════════
    @CacheEvict(
        value = {"products", "productList", "productsByCategory", "productCount"},
        allEntries = true
    )
    public void clearAllCaches() {
        log.debug("💣 ALL CACHES CLEARED — next request will hit the database");
    }


    /**
     * Simulates a slow database/network operation.
     * This makes the cache speedup visible — watch the response time difference!
     */
    private void simulateSlowOperation(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
