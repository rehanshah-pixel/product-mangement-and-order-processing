package com.college.productmanagement.service;

import com.college.productmanagement.dto.auth.AuthResponse;
import com.college.productmanagement.dto.auth.LoginRequest;
import com.college.productmanagement.dto.auth.RegisterRequest;
import com.college.productmanagement.entity.Cart;
import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.DuplicateResourceException;
import com.college.productmanagement.exception.ForbiddenException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.exception.UnauthorizedException;
import com.college.productmanagement.repository.CartRepository;
import com.college.productmanagement.repository.RoleRepository;
import com.college.productmanagement.repository.UserRepository;
import com.college.productmanagement.security.PasswordService;
import com.college.productmanagement.security.TokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CartRepository cartRepository;
    private final PasswordService passwordService;
    private final TokenService tokenService;
    private final UserService userService;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            CartRepository cartRepository,
            PasswordService passwordService,
            TokenService tokenService,
            UserService userService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.cartRepository = cartRepository;
        this.passwordService = passwordService;
        this.tokenService = tokenService;
        this.userService = userService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account already exists with email: " + normalizedEmail);
        }

        Role userRole = roleRepository.findByName(RoleName.USER)
                .orElseThrow(() -> new ResourceNotFoundException("Default USER role is not configured"));

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordService.hashPassword(request.password()));
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setRole(userRole);
        user.setEnabled(true);

        User savedUser = userRepository.save(user);
        cartRepository.save(new Cart(savedUser));

        String token = tokenService.generateToken(savedUser);
        return new AuthResponse(token, "Bearer", tokenService.getExpirationSeconds(), userService.toResponse(savedUser));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordService.verifyPassword(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        if (!user.isEnabled()) {
            throw new ForbiddenException("Your account is disabled. Please contact SUPER_ADMIN.");
        }

        String token = tokenService.generateToken(user);
        return new AuthResponse(token, "Bearer", tokenService.getExpirationSeconds(), userService.toResponse(user));
    }
}
