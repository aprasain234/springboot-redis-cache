package com.example.cache.config;

import com.example.cache.model.Product;
import com.example.cache.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 🌱 Database Seeder
 *
 * Runs on startup to pre-populate the H2 database with sample products.
 * This gives us data to query immediately so we can see caching in action.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final ProductRepository productRepository;

    @Override
    public void run(String... args) {
        log.info("🌱 Seeding database with sample products...");

        List<Product> products = List.of(
            Product.builder()
                .name("Gaming Laptop Pro")
                .category("ELECTRONICS")
                .price(new BigDecimal("1299.99"))
                .stockQuantity(50)
                .description("High-performance gaming laptop with RTX 4070")
                .build(),

            Product.builder()
                .name("Wireless Noise-Cancelling Headphones")
                .category("ELECTRONICS")
                .price(new BigDecimal("349.99"))
                .stockQuantity(120)
                .description("Premium over-ear headphones with 30hr battery")
                .build(),

            Product.builder()
                .name("Ergonomic Office Chair")
                .category("FURNITURE")
                .price(new BigDecimal("599.00"))
                .stockQuantity(30)
                .description("Lumbar support adjustable office chair")
                .build(),

            Product.builder()
                .name("Standing Desk 160cm")
                .category("FURNITURE")
                .price(new BigDecimal("799.00"))
                .stockQuantity(25)
                .description("Electric height-adjustable standing desk")
                .build(),

            Product.builder()
                .name("4K Webcam Ultra")
                .category("ELECTRONICS")
                .price(new BigDecimal("199.99"))
                .stockQuantity(75)
                .description("4K webcam with auto-focus for streaming/calls")
                .build(),

            Product.builder()
                .name("Mechanical Keyboard TKL")
                .category("ELECTRONICS")
                .price(new BigDecimal("149.99"))
                .stockQuantity(200)
                .description("Tenkeyless mechanical keyboard, Cherry MX Red switches")
                .build(),

            Product.builder()
                .name("The Clean Coder")
                .category("BOOKS")
                .price(new BigDecimal("39.99"))
                .stockQuantity(500)
                .description("A guide to professional software development by Robert Martin")
                .build(),

            Product.builder()
                .name("Designing Data-Intensive Applications")
                .category("BOOKS")
                .price(new BigDecimal("54.99"))
                .stockQuantity(300)
                .description("The big ideas behind reliable, scalable, maintainable systems")
                .build()
        );

        productRepository.saveAll(products);
        log.info("✅ Database seeded with {} products", products.size());
        log.info("🚀 Ready! Try: curl http://localhost:8080/api/products");
    }
}
