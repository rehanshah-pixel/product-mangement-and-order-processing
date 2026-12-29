package com.college.productmanagement.security;

import com.college.productmanagement.config.AuthenticatedUser;
import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordAndTokenServiceTest {

    @Test
    void passwordHashingAndVerificationShouldWork() {
        PasswordService passwordService = new PasswordService();
        String hash = passwordService.hashPassword("Secret@123");

        assertNotEquals("Secret@123", hash);
        assertTrue(passwordService.verifyPassword("Secret@123", hash));
        assertFalse(passwordService.verifyPassword("WrongPass", hash));
    }

    @Test
    void tokenGenerationAndValidationShouldRoundTripClaims() {
        TokenService tokenService = new TokenService("unit-test-secret-key-at-least-32-chars", 60);
        User user = new User();
        user.setId(42L);
        user.setEmail("alice@college.edu");
        user.setRole(new Role(RoleName.ADMIN, "Admin"));

        String token = tokenService.generateToken(user);
        AuthenticatedUser parsed = tokenService.validateAndParseToken(token);

        assertEquals(42L, parsed.userId());
        assertEquals("alice@college.edu", parsed.email());
        assertEquals(RoleName.ADMIN, parsed.role());
    }

    @Test
    void tamperedTokenShouldBeRejected() {
        TokenService tokenService = new TokenService("unit-test-secret-key-at-least-32-chars", 60);
        User user = new User();
        user.setId(1L);
        user.setEmail("bob@college.edu");
        user.setRole(new Role(RoleName.USER, "User"));

        String token = tokenService.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(UnauthorizedException.class, () -> tokenService.validateAndParseToken(tampered));
    }

    @Test
    void expiredTokenShouldBeRejected() {
        TokenService tokenService = new TokenService("unit-test-secret-key-at-least-32-chars", -1);
        User user = new User();
        user.setId(7L);
        user.setEmail("expired@college.edu");
        user.setRole(new Role(RoleName.USER, "User"));

        String token = tokenService.generateToken(user);
        assertThrows(UnauthorizedException.class, () -> tokenService.validateAndParseToken(token));
    }
}
