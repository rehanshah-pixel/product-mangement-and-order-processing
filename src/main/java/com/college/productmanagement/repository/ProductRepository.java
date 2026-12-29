package com.college.productmanagement.repository;

import com.college.productmanagement.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByEnabledTrueOrderByNameAsc();
    List<Product> findByCategoryIdAndEnabledTrueOrderByNameAsc(Long categoryId);
    List<Product> findByCategoryIdOrderByNameAsc(Long categoryId);
    List<Product> findByEnabledTrueAndNameContainingIgnoreCaseOrderByNameAsc(String keyword);
    Optional<Product> findBySkuIgnoreCase(String sku);
    boolean existsBySkuIgnoreCase(String sku);
}
