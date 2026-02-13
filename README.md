# 🚀 Spring Boot Redis Caching — Complete Learning Guide

## Project Structure

```
springboot-redis-cache/
├── pom.xml                          # Dependencies (Redis, Cache, JPA, H2)
├── docker-compose.yml               # Starts Redis + Redis Commander UI
└── src/main/
    ├── java/com/example/cache/
    │   ├── CacheApplication.java         # @EnableCaching lives here
    │   ├── config/
    │   │   ├── RedisConfig.java          # TTL, serialization, CacheManager setup
    │   │   └── DataInitializer.java      # Seeds DB with sample products
    │   ├── model/
    │   │   └── Product.java              # JPA entity (implements Serializable!)
    │   ├── repository/
    │   │   └── ProductRepository.java    # JPA repo (the "slow" data source)
    │   ├── service/
    │   │   └── ProductService.java       # ⭐ ALL the caching annotations here
    │   ├── controller/
    │   │   └── ProductController.java    # REST endpoints
    │   └── exception/
    │       ├── ProductNotFoundException.java
    │       └── GlobalExceptionHandler.java
    └── resources/
        └── application.yml              # Redis connection + cache TTL config
```

---

## 🧠 How Caching Works — The Big Picture

```
WITHOUT CACHE (every request hits DB):
  Request → Controller → Service → Repository → Database
                                                  ↑
                                         500ms query here 😭

WITH CACHE (only first request hits DB):
  1st Request → Controller → Service → [Cache MISS] → Repository → Database
                                             ↓ stores result in Redis
  2nd Request → Controller → Service → [Cache HIT] → returns from Redis ⚡
                                             ↑
                                       < 5ms! 😄
```

Spring implements this using **AOP (Aspect-Oriented Programming)**. When you annotate
a method with `@Cacheable`, Spring wraps your service in a **proxy object** at startup.
Every method call passes through this proxy, which handles all the cache logic automatically.

---

## ⚙️ How To Run

### Step 1: Start Redis
```bash
docker-compose up -d
# Redis runs on localhost:6379
# Redis Commander UI at http://localhost:8081 (see your cached keys visually!)
```

### Step 2: Start the App
```bash
./mvnw spring-boot:run
# App runs at http://localhost:8080
```

### Step 3: Watch caching in action
```bash
# First call — SLOW (cache miss, hits DB, ~500ms)
curl http://localhost:8080/api/products/1

# Second call — FAST (cache hit, returns from Redis, < 5ms)
curl http://localhost:8080/api/products/1

# You'll see in logs:
# First call:  "🔍 CACHE MISS — Fetching product 1 from DATABASE"
# Second call: (nothing logged — method never even runs!)
```

---

## 📖 The 3 Core Annotations Explained

### 1. `@Cacheable` — Read-Through Cache
```java
@Cacheable(value = "products", key = "#id")
public Product getProductById(Long id) {
    return repository.findById(id).orElseThrow(...);
}
```

**Behavior:**
- ✅ Cache HIT  → Returns cached value, method body **never executes**
- ❌ Cache MISS → Executes method, stores result, returns it

**What Redis key looks like:** `products::1`
**What Redis value looks like:**
```json
{
  "@class": "com.example.cache.model.Product",
  "id": 1,
  "name": "Gaming Laptop Pro",
  "category": "ELECTRONICS",
  "price": 1299.99
}
```

---

### 2. `@CachePut` — Always Write
```java
@CachePut(value = "products", key = "#result.id")
public Product createProduct(Product product) {
    return repository.save(product);  // Always runs!
}
```

**Behavior:**
- Method body **always executes** (no skipping!)
- Result is **always written to cache** (update or insert)
- Use for CREATE and UPDATE operations

**Why not use `@Cacheable` for updates?**
`@Cacheable` would see a cache hit and return stale data without updating! 🐛

---

### 3. `@CacheEvict` — Delete From Cache
```java
@CacheEvict(value = "products", key = "#id")
public void deleteProduct(Long id) {
    repository.deleteById(id);
}
```

**Behavior:**
- Removes the specified cache entry after method runs
- `allEntries = true` removes the **entire cache** (all keys)
- `beforeInvocation = true` removes cache entry even if method throws exception

---

### 4. `@Caching` — Multiple Annotations on One Method
```java
@Caching(evict = {
    @CacheEvict(value = "products", key = "#id"),
    @CacheEvict(value = "productList", allEntries = true),
    @CacheEvict(value = "productCount", allEntries = true)
})
public void deleteProduct(Long id) { ... }
```

Use when you need **multiple cache operations** on a single method.

---

## 🔑 SpEL — Cache Key Expressions

The `key` attribute uses **Spring Expression Language (SpEL)**:

| Expression            | Evaluates To                        | Use Case                          |
|-----------------------|-------------------------------------|-----------------------------------|
| `#id`                 | Value of parameter `id`             | Single parameter methods          |
| `#result.id`          | `id` field of returned object       | POST/PUT where you need result key|
| `'all'`               | Literal string `"all"`              | No-arg methods (fixed key)        |
| `#category.toUpperCase()` | Normalized category string      | Normalize before caching          |
| `#p0`                 | First parameter (positional)        | Alternative to param name         |
| `'search:'+#keyword`  | Compound key                        | Multi-param search methods        |

---

## ⏱️ TTL (Time To Live) — Per Cache Configuration

In `RedisConfig.java` we set different TTLs per cache:

```
products          → 30 minutes   (individual product; changes rarely)
productList       → 5 minutes    (full list; becomes stale quickly)
productsByCategory → 15 minutes  (medium freshness)
productCount      → 30 seconds   (changes frequently, keep very fresh)
```

After TTL expires, Redis automatically deletes the key.
The next request becomes a cache miss and re-fetches from DB.

---

## ⚠️ Common Pitfalls & How We Avoid Them

### 1. Self-Invocation (Cache Bypass 🐛)
```java
// ❌ WRONG — caching won't work!
public void methodA() {
    this.methodB();  // Calls internal object, bypasses Spring proxy
}

@Cacheable("products")
public Product methodB() { ... }

// ✅ CORRECT — inject the bean and call through it
@Autowired
private ProductService self;  // Or use ApplicationContext to get the bean

public void methodA() {
    self.methodB();  // Goes through Spring proxy, cache works!
}
```

### 2. Non-Serializable Class (ClassCastException 💣)
```java
// ❌ WRONG
public class Product { ... }  // Not serializable!

// ✅ CORRECT
public class Product implements Serializable {
    private static final long serialVersionUID = 1L;
    ...
}
```

### 3. Forgetting to Evict on Delete (Stale Data 👻)
```java
// ❌ WRONG — deleted product stays in cache!
public void deleteProduct(Long id) {
    repository.deleteById(id);
}

// ✅ CORRECT — always evict on delete
@CacheEvict(value = "products", key = "#id")
public void deleteProduct(Long id) {
    repository.deleteById(id);
}
```

### 4. Caching Null Values (NPE risk)
```java
// In RedisConfig, we set:
.disableCachingNullValues()
// This prevents null from being stored in cache,
// so a DB record that doesn't exist forces a DB lookup every time.
```

---

## 🔍 Inspecting Cache State

### Via Redis CLI
```bash
# Enter Redis CLI
docker exec -it redis-cache redis-cli

# List ALL keys
KEYS *

# Get a specific cached product
GET "products::1"

# Check TTL (time remaining before expiry)
TTL "products::1"

# Delete a specific key manually
DEL "products::1"

# Clear everything
FLUSHALL
```

### Via Spring Actuator
```bash
# List all caches
GET http://localhost:8080/actuator/caches

# Clear a specific cache
DELETE http://localhost:8080/actuator/caches/products
```

### Via Redis Commander UI
Open `http://localhost:8081` to see a visual Redis key browser!

---

## 🧪 Testing The Cache — Step by Step

```bash
# 1. Get all products (SLOW first time ~800ms)
curl http://localhost:8080/api/products

# 2. Get all products again (FAST this time ~5ms — from Redis!)
curl http://localhost:8080/api/products

# 3. Get product by ID (SLOW first time)
curl http://localhost:8080/api/products/1

# 4. Get same product (FAST — cache hit!)
curl http://localhost:8080/api/products/1

# 5. Update the product — cache gets refreshed automatically
curl -X PUT http://localhost:8080/api/products/1 \
  -H "Content-Type: application/json" \
  -d '{"name":"Updated Laptop","category":"ELECTRONICS","price":999.99,"stockQuantity":45}'

# 6. Get product again — returns UPDATED data (not stale!)
curl http://localhost:8080/api/products/1

# 7. Delete product — cache entry removed
curl -X DELETE http://localhost:8080/api/products/1

# 8. Get deleted product — 404 (correctly not in cache)
curl http://localhost:8080/api/products/1

# 9. Clear ALL caches manually
curl -X DELETE http://localhost:8080/api/products/cache/clear

# 10. Search with caching
curl "http://localhost:8080/api/products/search?keyword=laptop&maxPrice=2000"
```

---

## 📊 Cache Strategies Summary

| Strategy         | Annotation     | When to Use                          |
|------------------|----------------|--------------------------------------|
| Cache-Aside      | `@Cacheable`   | Read-heavy data, expensive queries   |
| Write-Through    | `@CachePut`    | Keep cache always in sync on writes  |
| Cache Invalidation | `@CacheEvict`| After delete/major data changes      |
| Compound ops     | `@Caching`     | Multiple caches affected by one op   |

---

## 🏗️ Architecture Overview

```
┌──────────────┐    HTTP     ┌──────────────────┐
│   Client     │────────────▶│  ProductController│
└──────────────┘             └────────┬─────────┘
                                      │ calls
                             ┌────────▼─────────┐
                             │  [Spring AOP      │
                             │   Cache Proxy]    │
                             └────────┬─────────┘
                               ┌──────┴──────┐
                         HIT ──▶    Redis    ◀─── MISS (stores result)
                               └─────────────┘
                                      │ on MISS
                             ┌────────▼─────────┐
                             │  ProductService   │
                             └────────┬─────────┘
                                      │
                             ┌────────▼─────────┐
                             │ ProductRepository │
                             └────────┬─────────┘
                                      │
                             ┌────────▼─────────┐
                             │   H2 Database     │
                             └──────────────────┘
```
