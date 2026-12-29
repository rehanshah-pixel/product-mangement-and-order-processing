package com.college.productmanagement.controller;

import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.category.CategoryRequest;
import com.college.productmanagement.dto.category.CategoryResponse;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryResponse>> getActiveCategories() {
        return ResponseEntity.ok(categoryService.getActiveCategories());
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<CategoryResponse> getCategoryById(@PathVariable Long id) {
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

    @GetMapping("/super-admin/categories")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<List<CategoryResponse>> getAllCategories() {
        return ResponseEntity.ok(categoryService.getAllCategories());
    }

    @PostMapping("/super-admin/categories")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(request));
    }

    @PutMapping("/super-admin/categories/{id}")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<CategoryResponse> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request
    ) {
        return ResponseEntity.ok(categoryService.updateCategory(id, request));
    }

    @PatchMapping("/super-admin/categories/{id}/status")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<CategoryResponse> updateCategoryStatus(
            @PathVariable Long id,
            @RequestParam boolean active
    ) {
        return ResponseEntity.ok(categoryService.updateCategoryStatus(id, active));
    }

    @DeleteMapping("/super-admin/categories/{id}")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<Map<String, Object>> deactivateCategory(@PathVariable Long id) {
        CategoryResponse updated = categoryService.updateCategoryStatus(id, false);
        return ResponseEntity.ok(Map.of(
                "message", "Category deactivated successfully",
                "category", updated
        ));
    }
}
