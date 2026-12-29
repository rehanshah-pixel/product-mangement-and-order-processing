package com.college.productmanagement.controller;

import com.college.productmanagement.config.CurrentUser;
import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.cart.AddToCartRequest;
import com.college.productmanagement.dto.cart.CartResponse;
import com.college.productmanagement.dto.cart.CartValidationResponse;
import com.college.productmanagement.dto.cart.UpdateCartItemRequest;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(HttpServletRequest request) {
        return ResponseEntity.ok(cartService.getCart(CurrentUser.get(request).userId()));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @Valid @RequestBody AddToCartRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addItem(CurrentUser.get(request).userId(), body));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateItem(
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCartItemRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(cartService.updateItemQuantity(CurrentUser.get(request).userId(), itemId, body));
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> removeItem(@PathVariable Long itemId, HttpServletRequest request) {
        return ResponseEntity.ok(cartService.removeItem(CurrentUser.get(request).userId(), itemId));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, String>> clearCart(HttpServletRequest request) {
        cartService.clearCart(CurrentUser.get(request).userId());
        return ResponseEntity.ok(Map.of("message", "Cart cleared successfully"));
    }

    @PostMapping("/validate")
    public ResponseEntity<CartValidationResponse> validateCart(HttpServletRequest request) {
        return ResponseEntity.ok(cartService.validateCart(CurrentUser.get(request).userId()));
    }
}
