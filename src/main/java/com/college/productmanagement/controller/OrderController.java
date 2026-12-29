package com.college.productmanagement.controller;

import com.college.productmanagement.config.CurrentUser;
import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.order.CheckoutRequest;
import com.college.productmanagement.dto.order.OrderResponse;
import com.college.productmanagement.dto.order.UpdateOrderStatusRequest;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ---- USER order & checkout endpoints ----

    @PostMapping("/orders/checkout")
    @RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<OrderResponse> checkout(
            @Valid @RequestBody CheckoutRequest body,
            HttpServletRequest request
    ) {
        OrderResponse order = orderService.checkout(CurrentUser.get(request).userId(), body);
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    @GetMapping("/orders")
    @RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<List<OrderResponse>> getMyOrders(HttpServletRequest request) {
        return ResponseEntity.ok(orderService.getMyOrders(CurrentUser.get(request).userId()));
    }

    @GetMapping("/orders/{id}")
    @RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<OrderResponse> getMyOrderById(@PathVariable Long id, HttpServletRequest request) {
        return ResponseEntity.ok(orderService.getMyOrderById(CurrentUser.get(request).userId(), id));
    }

    // ---- SUPER_ADMIN order management endpoints ----

    @GetMapping("/super-admin/orders")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<List<OrderResponse>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @GetMapping("/super-admin/orders/{id}")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @PatchMapping("/super-admin/orders/{id}/status")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest body
    ) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, body.status()));
    }
}
