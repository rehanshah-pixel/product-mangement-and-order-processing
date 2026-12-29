package com.college.productmanagement.service;

import com.college.productmanagement.dto.product.ProductCreateRequest;
import com.college.productmanagement.dto.product.ProductResponse;
import com.college.productmanagement.dto.product.ProductUpdateRequest;
import com.college.productmanagement.entity.Category;
import com.college.productmanagement.entity.Inventory;
import com.college.productmanagement.entity.Product;
import com.college.productmanagement.exception.DuplicateResourceException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.repository.InventoryRepository;
import com.college.productmanagement.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final CategoryService categoryService;

    public ProductService(
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            CategoryService categoryService
    ) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getEnabledProducts(Long categoryId, String search) {
        List<Product> products;
        if (categoryId != null) {
            categoryService.findCategoryOrThrow(categoryId);
            products = productRepository.findByCategoryIdAndEnabledTrueOrderByNameAsc(categoryId);
        } else if (search != null && !search.isBlank()) {
            products = productRepository.findByEnabledTrueAndNameContainingIgnoreCaseOrderByNameAsc(search.trim());
        } else {
            products = productRepository.findByEnabledTrueOrderByNameAsc();
        }
        return products.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts(Long categoryId) {
        List<Product> products;
        if (categoryId != null) {
            categoryService.findCategoryOrThrow(categoryId);
            products = productRepository.findByCategoryIdOrderByNameAsc(categoryId);
        } else {
            products = productRepository.findAll();
        }
        return products.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id, boolean includeDisabled) {
        Product product = findProductOrThrow(id);
        if (!includeDisabled && !product.isEnabled()) {
            throw new ResourceNotFoundException("Product not found with ID: " + id);
        }
        return toResponse(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductCreateRequest request) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new DuplicateResourceException("Product already exists with SKU: " + normalizedSku);
        }

        Product product = new Product();
        product.setName(request.name().trim());
        product.setSku(normalizedSku);
        product.setDescription(request.description() != null ? request.description().trim() : null);
        product.setPrice(request.price());
        product.setEnabled(request.enabled() == null || request.enabled());

        if (request.categoryId() != null) {
            Category category = categoryService.findCategoryOrThrow(request.categoryId());
            product.setCategory(category);
        }

        Product savedProduct = productRepository.save(product);
        Inventory inventory = new Inventory(savedProduct, request.initialStock());
        inventoryRepository.save(inventory);

        return toResponse(savedProduct, inventory.getAvailableQuantity());
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductUpdateRequest request) {
        Product product = findProductOrThrow(id);
        product.setName(request.name().trim());
        product.setDescription(request.description() != null ? request.description().trim() : null);
        product.setPrice(request.price());
        if (request.enabled() != null) {
            product.setEnabled(request.enabled());
        }
        if (request.categoryId() != null) {
            Category category = categoryService.findCategoryOrThrow(request.categoryId());
            product.setCategory(category);
        }
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updatePrice(Long id, BigDecimal price) {
        Product product = findProductOrThrow(id);
        product.setPrice(price);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updateInventory(Long id, int availableQuantity) {
        Product product = findProductOrThrow(id);
        Inventory inventory = inventoryRepository.findByProductId(id)
                .orElseGet(() -> new Inventory(product, 0));
        inventory.setAvailableQuantity(availableQuantity);
        Inventory saved = inventoryRepository.save(inventory);
        return toResponse(product, saved.getAvailableQuantity());
    }

    @Transactional
    public ProductResponse updateStatus(Long id, boolean enabled) {
        Product product = findProductOrThrow(id);
        product.setEnabled(enabled);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse assignCategory(Long productId, Long categoryId) {
        Product product = findProductOrThrow(productId);
        Category category = categoryService.findCategoryOrThrow(categoryId);
        product.setCategory(category);
        return toResponse(productRepository.save(product));
    }

    public Product findProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
    }

    public ProductResponse toResponse(Product product) {
        int stock = inventoryRepository.findByProductId(product.getId())
                .map(Inventory::getAvailableQuantity)
                .orElse(0);
        return toResponse(product, stock);
    }

    private ProductResponse toResponse(Product product, int availableQuantity) {
        Category category = product.getCategory();
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getDescription(),
                product.getPrice(),
                product.isEnabled(),
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                availableQuantity,
                availableQuantity > 0,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
