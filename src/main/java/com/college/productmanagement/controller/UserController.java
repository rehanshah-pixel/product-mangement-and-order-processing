package com.college.productmanagement.controller;

import com.college.productmanagement.config.CurrentUser;
import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.user.UpdateUserRoleRequest;
import com.college.productmanagement.dto.user.UpdateUserStatusRequest;
import com.college.productmanagement.dto.user.UserResponse;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users/me")
    @RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
    public ResponseEntity<UserResponse> getMyProfile(HttpServletRequest request) {
        return ResponseEntity.ok(userService.getProfile(CurrentUser.get(request).userId()));
    }

    @GetMapping("/super-admin/users")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/super-admin/users/{id}")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @PatchMapping("/super-admin/users/{id}/role")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<UserResponse> updateUserRole(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRoleRequest body,
            HttpServletRequest request
    ) {
        Long actingAdminId = CurrentUser.get(request).userId();
        return ResponseEntity.ok(userService.updateUserRole(id, body.role(), actingAdminId));
    }

    @PatchMapping("/super-admin/users/{id}/status")
    @RequireRole(RoleName.SUPER_ADMIN)
    public ResponseEntity<UserResponse> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest body,
            HttpServletRequest request
    ) {
        Long actingAdminId = CurrentUser.get(request).userId();
        return ResponseEntity.ok(userService.updateUserStatus(id, body.enabled(), actingAdminId));
    }
}
