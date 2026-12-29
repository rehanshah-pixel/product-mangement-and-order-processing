package com.college.productmanagement.service;

import com.college.productmanagement.dto.order.CheckoutRequest;
import com.college.productmanagement.dto.order.OrderItemResponse;
import com.college.productmanagement.dto.order.OrderResponse;
import com.college.productmanagement.entity.*;
import com.college.productmanagement.entity.enums.OrderStatus;
import com.college.productmanagement.entity.enums.PaymentStatus;
import com.college.productmanagement.exception.BadRequestException;
import com.college.productmanagement.exception.InsufficientInventoryException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.repository.CartItemRepository;
import com.college.productmanagement.repository.InventoryRepository;
import com.college.productmanagement.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class OrderService {

    private static final DateTimeFormatter ORDER_TS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final CartItemRepository cartItemRepository;
    private final CartService cartService;
    private final AddressService addressService;

    public OrderService(
            OrderRepository orderRepository,
            InventoryRepository inventoryRepository,
            CartItemRepository cartItemRepository,
            CartService cartService,
            AddressService addressService
    ) {
        this.orderRepository = orderRepository;
        this.inventoryRepository = inventoryRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartService = cartService;
        this.addressService = addressService;
    }

    /**
     * Core checkout flow enforcing all assignment rules:
     * 1. Validates shipping address belongs to user.
     * 2. Mandatory cart validation BEFORE payment (rejects disabled products / insufficient stock).
     * 3. Locks inventory rows in deterministic order (pessimistic write lock) and re-checks stock.
     * 4. Simulates payment (if payment fails, throws exception so transaction rolls back & stock stays untouched).
     * 5. Reduces inventory ONLY after successful payment/order creation.
     * 6. Clears cart items upon success.
     */
    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        Cart cart = cartService.getOrCreateCart(userId);
        Address shippingAddress = addressService.findOwnedAddressOrThrow(request.addressId(), userId);

        // Step 1: Mandatory cart validation before payment
        List<CartItem> cartItems = cartService.validateCartItemsOrThrow(cart);

        // Step 2: Sort by product ID to acquire inventory locks deterministically (deadlock prevention)
        List<CartItem> sortedItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        Map<Long, Inventory> lockedInventories = new HashMap<>();
        List<String> insufficientDetails = new ArrayList<>();
        for (CartItem item : sortedItems) {
            Product product = item.getProduct();
            Inventory inventory = inventoryRepository.findByProductIdForUpdate(product.getId())
                    .orElseThrow(() -> new InsufficientInventoryException(
                            "Inventory record missing for product '" + product.getName() + "'"
                    ));
            if (inventory.getAvailableQuantity() < item.getQuantity()) {
                insufficientDetails.add(
                        "Product '" + product.getName() + "' (ID " + product.getId()
                                + "): requested " + item.getQuantity()
                                + ", available " + inventory.getAvailableQuantity()
                );
            }
            lockedInventories.put(product.getId(), inventory);
        }

        if (!insufficientDetails.isEmpty()) {
            throw new InsufficientInventoryException(
                    "Checkout failed due to insufficient inventory", insufficientDetails
            );
        }

        // Step 3: Payment processing (simulated for college demo)
        if (Boolean.TRUE.equals(request.simulatePaymentFailure())) {
            throw new BadRequestException(
                    "Payment failed. Order was not placed and inventory was NOT reduced."
            );
        }
        String paymentReference = "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // Step 4: Create order & deduct inventory atomically
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUser(cart.getUser());
        order.setAddress(shippingAddress);
        order.setShippingAddressSnapshot(shippingAddress.toFormattedSummary());
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentMethod(request.paymentMethod().trim().toUpperCase());
        order.setPaymentReference(paymentReference);

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem item : sortedItems) {
            Product product = item.getProduct();
            Inventory inventory = lockedInventories.get(product.getId());
            inventory.setAvailableQuantity(inventory.getAvailableQuantity() - item.getQuantity());
            inventoryRepository.save(inventory);

            OrderItem orderItem = new OrderItem(product, product.getName(), product.getPrice(), item.getQuantity());
            order.addItem(orderItem);
            totalAmount = totalAmount.add(orderItem.getLineTotal());
        }
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);

        // Step 5: Clear cart after successful order
        cartItemRepository.deleteByCartId(cart.getId());

        return toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(Long userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrderById(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));
        return toResponse(order);
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BadRequestException("Cannot change status of an already cancelled order");
        }
        if (order.getStatus() == OrderStatus.DELIVERED && newStatus == OrderStatus.CANCELLED) {
            throw new BadRequestException("Cannot cancel an order that has already been delivered");
        }

        // Restore stock when an un-delivered order is cancelled
        if (newStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                Inventory inventory = inventoryRepository.findByProductIdForUpdate(item.getProduct().getId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Inventory not found for product ID: " + item.getProduct().getId()
                        ));
                inventory.setAvailableQuantity(inventory.getAvailableQuantity() + item.getQuantity());
                inventoryRepository.save(inventory);
            }
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }

        order.setStatus(newStatus);
        return toResponse(orderRepository.save(order));
    }

    private String generateOrderNumber() {
        String ts = LocalDateTime.now().format(ORDER_TS_FORMAT);
        String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        return "ORD-" + ts + "-" + suffix;
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getId(),
                        item.getProduct().getId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getLineTotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getId(),
                order.getUser().getEmail(),
                order.getAddress().getId(),
                order.getShippingAddressSnapshot(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getPaymentMethod(),
                order.getPaymentReference(),
                order.getTotalAmount(),
                itemResponses,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
