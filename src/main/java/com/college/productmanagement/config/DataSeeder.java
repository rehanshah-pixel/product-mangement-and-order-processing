package com.college.productmanagement.config;

import com.college.productmanagement.entity.*;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.repository.*;
import com.college.productmanagement.security.PasswordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Seeds default roles, demo accounts for each role, sample categories, products, and inventory.
 * Idempotent: safe to run on every startup. Disable via app.seed.enabled=false.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final PasswordService passwordService;

    public DataSeeder(
            RoleRepository roleRepository,
            UserRepository userRepository,
            CartRepository cartRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            PasswordService passwordService
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.passwordService = passwordService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Role userRole = ensureRole(RoleName.USER, "Standard customer role");
        Role adminRole = ensureRole(RoleName.ADMIN, "Product and inventory manager role");
        Role superAdminRole = ensureRole(RoleName.SUPER_ADMIN, "Full system administrator role");

        ensureUser("Super Admin", "superadmin@college.edu", "SuperAdmin@123", "9000000001", superAdminRole);
        ensureUser("Store Admin", "admin@college.edu", "Admin@123", "9000000002", adminRole);
        ensureUser("Demo Student", "user@college.edu", "User@123", "9000000003", userRole);

        Category electronics = ensureCategory("Electronics", "Laptops, audio gear, and accessories");
        Category books = ensureCategory("Books", "Academic textbooks and programming guides");
        Category stationery = ensureCategory("Stationery", "Notebooks, pens, and desk essentials");

        ensureProduct("Wireless Headphones", "ELEC-HD-001", "Noise-cancelling over-ear Bluetooth headphones",
                new BigDecimal("2999.00"), 25, electronics, true);
        ensureProduct("Mechanical Keyboard", "ELEC-KB-002", "Compact RGB mechanical keyboard with tactile switches",
                new BigDecimal("3499.00"), 15, electronics, true);
        ensureProduct("USB-C Hub 7-in-1", "ELEC-HB-003", "HDMI, USB 3.0, SD reader, and PD pass-through hub",
                new BigDecimal("1899.00"), 4, electronics, true);
        ensureProduct("Spring Boot in Action", "BOOK-SB-001", "Practical guide to building Spring Boot REST APIs",
                new BigDecimal("799.00"), 40, books, true);
        ensureProduct("Database Systems Concepts", "BOOK-DB-002", "Comprehensive relational DB and SQL textbook",
                new BigDecimal("1199.00"), 20, books, true);
        ensureProduct("Spiral Notebook Pack (5)", "STAT-NB-001", "A4 ruled spiral notebooks, 200 pages each",
                new BigDecimal("499.00"), 60, stationery, true);

        log.info("DataSeeder completed: roles, demo users, categories, products, and inventory verified.");
    }

    private Role ensureRole(RoleName name, String description) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(new Role(name, description)));
    }

    private void ensureUser(String name, String email, String rawPassword, String phone, Role role) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordService.hashPassword(rawPassword));
        user.setPhone(phone);
        user.setRole(role);
        user.setEnabled(true);
        User saved = userRepository.save(user);
        cartRepository.save(new Cart(saved));
    }

    private Category ensureCategory(String name, String description) {
        return categoryRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> categoryRepository.save(new Category(name, description)));
    }

    private void ensureProduct(
            String name, String sku, String description, BigDecimal price, int stock, Category category, boolean enabled
    ) {
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            return;
        }
        Product product = new Product();
        product.setName(name);
        product.setSku(sku);
        product.setDescription(description);
        product.setPrice(price);
        product.setCategory(category);
        product.setEnabled(enabled);
        Product saved = productRepository.save(product);
        inventoryRepository.save(new Inventory(saved, stock));
    }
}
