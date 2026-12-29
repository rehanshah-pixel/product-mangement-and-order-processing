package com.college.productmanagement.controller;

import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.product.*;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    // ---- Public / USER endpoints ----

    @GetMapping("/products")
    public ResponseEntity<List<ProductResponse>> getProducts(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(productService.getEnabledProducts(categoryId, search));
    }

    @GetMapping("/products/category/{categoryId}")
    public ResponseEntity<List<ProductResponse>> getProductsByCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(productService.getEnabledProducts(categoryId, null));
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id, false));
    }

    // ---- ADMIN & SUPER_ADMIN endpoints ----

    @GetMapping("/admin/products")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<List<ProductResponse>> getAllProductsForAdmin(
            @RequestParam(required = false) Long categoryId
    ) {
        return ResponseEntity.ok(productService.getAllProducts(categoryId));
    }

    @GetMapping("/admin/products/{id}")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> getProductByIdForAdmin(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id, true));
    }

    @PostMapping("/admin/products")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @PutMapping("/admin/products/{id}")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request
    ) {
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @PatchMapping("/admin/products/{id}/price")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> updatePrice(
            @PathVariable Long id,
            @Valid @RequestBody ProductPriceRequest request
    ) {
        return ResponseEntity.ok(productService.updatePrice(id, request.price()));
    }

    @PatchMapping("/admin/products/{id}/inventory")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> updateInventory(
            @PathVariable Long id,
            @Valid @RequestBody ProductInventoryRequest request
    ) {
        return ResponseEntity.ok(productService.updateInventory(id, request.availableQuantity()));
    }

    @PatchMapping("/admin/products/{id}/status")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody ProductStatusRequest request
    ) {
        return ResponseEntity.ok(productService.updateStatus(id, request.enabled()));
    }

    @PatchMapping("/admin/products/{id}/category")
    @RequireRole({RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<ProductResponse> assignCategory(
            @PathVariable Long id,
            @Valid @RequestBody ProductCategoryAssignRequest request
    ) {
        return ResponseEntity.ok(productService.assignCategory(id, request.categoryId()));
    }
}
