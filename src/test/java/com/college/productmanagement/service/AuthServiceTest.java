package com.college.productmanagement.service;

import com.college.productmanagement.dto.auth.AuthResponse;
import com.college.productmanagement.dto.auth.LoginRequest;
import com.college.productmanagement.dto.auth.RegisterRequest;
import com.college.productmanagement.entity.Cart;
import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.DuplicateResourceException;
import com.college.productmanagement.exception.UnauthorizedException;
import com.college.productmanagement.repository.CartRepository;
import com.college.productmanagement.repository.RoleRepository;
import com.college.productmanagement.repository.UserRepository;
import com.college.productmanagement.security.PasswordService;
import com.college.productmanagement.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private CartRepository cartRepository;

    private PasswordService passwordService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService();
        TokenService tokenService = new TokenService("auth-service-test-secret-key-2026-value", 60);
        UserService userService = new UserService(userRepository, roleRepository);
        authService = new AuthService(userRepository, roleRepository, cartRepository, passwordService, tokenService, userService);
    }

    @Test
    void registerShouldCreateUserWithDefaultRoleAndCart() {
        RegisterRequest request = new RegisterRequest("John Doe", "john@college.edu", "Pass@123", "9876543210");
        Role userRole = new Role(RoleName.USER, "Standard user");

        when(userRepository.existsByEmailIgnoreCase("john@college.edu")).thenReturn(false);
        when(roleRepository.findByName(RoleName.USER)).thenReturn(Optional.of(userRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        AuthResponse response = authService.register(request);

        assertNotNull(response.token());
        assertEquals("Bearer", response.tokenType());
        assertEquals(RoleName.USER, response.user().role());
        assertEquals("john@college.edu", response.user().email());
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    void registerShouldRejectDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Jane", "dup@college.edu", "Pass@123", null);
        when(userRepository.existsByEmailIgnoreCase("dup@college.edu")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginShouldRejectWrongPassword() {
        User user = new User();
        user.setId(1L);
        user.setEmail("john@college.edu");
        user.setPasswordHash(passwordService.hashPassword("Correct@123"));
        user.setRole(new Role(RoleName.USER, "User"));
        user.setEnabled(true);

        when(userRepository.findByEmailIgnoreCase("john@college.edu")).thenReturn(Optional.of(user));

        assertThrows(UnauthorizedException.class,
                () -> authService.login(new LoginRequest("john@college.edu", "Wrong@123")));
    }
}
