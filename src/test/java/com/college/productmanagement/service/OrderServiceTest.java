package com.college.productmanagement.service;

import com.college.productmanagement.dto.order.CheckoutRequest;
import com.college.productmanagement.dto.order.OrderResponse;
import com.college.productmanagement.entity.*;
import com.college.productmanagement.entity.enums.OrderStatus;
import com.college.productmanagement.entity.enums.PaymentStatus;
import com.college.productmanagement.exception.BadRequestException;
import com.college.productmanagement.exception.CartValidationException;
import com.college.productmanagement.exception.InsufficientInventoryException;
import com.college.productmanagement.repository.CartItemRepository;
import com.college.productmanagement.repository.InventoryRepository;
import com.college.productmanagement.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private CartService cartService;
    @Mock
    private AddressService addressService;

    private OrderService orderService;
    private User user;
    private Cart cart;
    private Address address;
    private Product product;
    private CartItem cartItem;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, inventoryRepository, cartItemRepository, cartService, addressService);

        user = new User();
        user.setId(1L);
        user.setEmail("student@college.edu");

        cart = new Cart(user);
        cart.setId(10L);

        address = new Address();
        address.setId(20L);
        address.setUser(user);
        address.setRecipientName("Student");
        address.setPhone("9876543210");
        address.setStreetLine1("Hostel Block B");
        address.setCity("Bengaluru");
        address.setState("Karnataka");
        address.setPostalCode("560001");
        address.setCountry("India");

        product = new Product();
        product.setId(30L);
        product.setName("Mechanical Keyboard");
        product.setSku("KB-001");
        product.setPrice(new BigDecimal("3500.00"));
        product.setEnabled(true);

        cartItem = new CartItem(cart, product, 2);
        inventory = new Inventory(product, 5);
    }

    @Test
    void checkoutShouldReduceInventoryCreateOrderAndClearCart() {
        when(cartService.getOrCreateCart(1L)).thenReturn(cart);
        when(addressService.findOwnedAddressOrThrow(20L, 1L)).thenReturn(address);
        when(cartService.validateCartItemsOrThrow(cart)).thenReturn(List.of(cartItem));
        when(inventoryRepository.findByProductIdForUpdate(30L)).thenReturn(Optional.of(inventory));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(99L);
            return o;
        });

        OrderResponse response = orderService.checkout(1L, new CheckoutRequest(20L, "UPI", false));

        assertEquals(99L, response.id());
        assertEquals(OrderStatus.CONFIRMED, response.status());
        assertEquals(PaymentStatus.PAID, response.paymentStatus());
        assertEquals(new BigDecimal("7000.00"), response.totalAmount());
        assertEquals(3, inventory.getAvailableQuantity());
        verify(inventoryRepository).save(inventory);
        verify(cartItemRepository).deleteByCartId(10L);
    }

    @Test
    void checkoutShouldFailBeforePaymentWhenCartValidationFails() {
        when(cartService.getOrCreateCart(1L)).thenReturn(cart);
        when(addressService.findOwnedAddressOrThrow(20L, 1L)).thenReturn(address);
        when(cartService.validateCartItemsOrThrow(cart))
                .thenThrow(new CartValidationException("Cart invalid", List.of("Insufficient stock")));

        assertThrows(CartValidationException.class,
                () -> orderService.checkout(1L, new CheckoutRequest(20L, "CARD", false)));

        assertEquals(5, inventory.getAvailableQuantity());
        verify(orderRepository, never()).save(any());
        verify(cartItemRepository, never()).deleteByCartId(any());
    }

    @Test
    void checkoutShouldFailWhenLockedInventoryIsInsufficient() {
        inventory.setAvailableQuantity(1);
        when(cartService.getOrCreateCart(1L)).thenReturn(cart);
        when(addressService.findOwnedAddressOrThrow(20L, 1L)).thenReturn(address);
        when(cartService.validateCartItemsOrThrow(cart)).thenReturn(List.of(cartItem));
        when(inventoryRepository.findByProductIdForUpdate(30L)).thenReturn(Optional.of(inventory));

        assertThrows(InsufficientInventoryException.class,
                () -> orderService.checkout(1L, new CheckoutRequest(20L, "CARD", false)));

        assertEquals(1, inventory.getAvailableQuantity());
        verify(orderRepository, never()).save(any());
        verify(cartItemRepository, never()).deleteByCartId(any());
    }

    @Test
    void checkoutShouldNotReduceInventoryWhenPaymentFails() {
        when(cartService.getOrCreateCart(1L)).thenReturn(cart);
        when(addressService.findOwnedAddressOrThrow(20L, 1L)).thenReturn(address);
        when(cartService.validateCartItemsOrThrow(cart)).thenReturn(List.of(cartItem));
        when(inventoryRepository.findByProductIdForUpdate(30L)).thenReturn(Optional.of(inventory));

        assertThrows(BadRequestException.class,
                () -> orderService.checkout(1L, new CheckoutRequest(20L, "CARD", true)));

        assertEquals(5, inventory.getAvailableQuantity());
        verify(orderRepository, never()).save(any());
        verify(inventoryRepository, never()).save(any());
        verify(cartItemRepository, never()).deleteByCartId(any());
    }

    @Test
    void cancelOrderShouldRestoreInventory() {
        Order order = new Order();
        order.setId(50L);
        order.setUser(user);
        order.setAddress(address);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.addItem(new OrderItem(product, product.getName(), product.getPrice(), 2));

        when(orderRepository.findById(50L)).thenReturn(Optional.of(order));
        when(inventoryRepository.findByProductIdForUpdate(30L)).thenReturn(Optional.of(inventory));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = orderService.updateOrderStatus(50L, OrderStatus.CANCELLED);

        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(PaymentStatus.REFUNDED, response.paymentStatus());
        assertEquals(7, inventory.getAvailableQuantity());
    }
}
