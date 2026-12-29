package com.college.productmanagement.service;

import com.college.productmanagement.dto.cart.AddToCartRequest;
import com.college.productmanagement.dto.cart.CartValidationResponse;
import com.college.productmanagement.entity.*;
import com.college.productmanagement.exception.InsufficientInventoryException;
import com.college.productmanagement.exception.ProductDisabledException;
import com.college.productmanagement.repository.CartItemRepository;
import com.college.productmanagement.repository.CartRepository;
import com.college.productmanagement.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private ProductService productService;
    @Mock
    private UserService userService;

    private CartService cartService;
    private Cart cart;
    private Product laptop;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartRepository, cartItemRepository, inventoryRepository, productService, userService);
        User user = new User();
        user.setId(1L);
        cart = new Cart(user);
        cart.setId(100L);

        laptop = new Product();
        laptop.setId(5L);
        laptop.setName("Laptop");
        laptop.setSku("LAP-001");
        laptop.setPrice(new BigDecimal("50000.00"));
        laptop.setEnabled(true);
    }

    @Test
    void addItemShouldFailWhenProductIsDisabled() {
        laptop.setEnabled(false);
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(productService.findProductOrThrow(5L)).thenReturn(laptop);

        assertThrows(ProductDisabledException.class,
                () -> cartService.addItem(1L, new AddToCartRequest(5L, 1)));
    }

    @Test
    void addItemShouldFailWhenQuantityExceedsInventory() {
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(productService.findProductOrThrow(5L)).thenReturn(laptop);
        when(inventoryRepository.findByProductId(5L)).thenReturn(Optional.of(new Inventory(laptop, 2)));
        when(cartItemRepository.findByCartIdAndProductId(100L, 5L)).thenReturn(Optional.empty());

        assertThrows(InsufficientInventoryException.class,
                () -> cartService.addItem(1L, new AddToCartRequest(5L, 3)));
    }

    @Test
    void validateCartShouldReportInsufficientInventoryAndDisabledProducts() {
        Product disabledProduct = new Product();
        disabledProduct.setId(6L);
        disabledProduct.setName("Old Phone");
        disabledProduct.setPrice(new BigDecimal("10000.00"));
        disabledProduct.setEnabled(false);

        CartItem item1 = new CartItem(cart, laptop, 5);
        CartItem item2 = new CartItem(cart, disabledProduct, 1);

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdOrderByIdAsc(100L)).thenReturn(List.of(item1, item2));
        when(inventoryRepository.findByProductId(5L)).thenReturn(Optional.of(new Inventory(laptop, 2)));

        CartValidationResponse result = cartService.validateCart(1L);

        assertFalse(result.valid());
        assertEquals(2, result.issues().size());
        assertTrue(result.issues().get(0).contains("Insufficient inventory"));
        assertTrue(result.issues().get(1).contains("disabled"));
    }
}
