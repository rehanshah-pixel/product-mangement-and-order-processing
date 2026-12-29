package com.college.productmanagement.config;

import com.college.productmanagement.controller.CategoryController;
import com.college.productmanagement.controller.ProductController;
import com.college.productmanagement.dto.product.ProductCreateRequest;
import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.ForbiddenException;
import com.college.productmanagement.exception.UnauthorizedException;
import com.college.productmanagement.repository.UserRepository;
import com.college.productmanagement.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthInterceptorTest {

    @Mock
    private UserRepository userRepository;

    private TokenService tokenService;
    private AuthInterceptor authInterceptor;

    @BeforeEach
    void setUp() {
        tokenService = new TokenService("interceptor-test-secret-key-2026-value", 60);
        authInterceptor = new AuthInterceptor(tokenService, userRepository);
    }

    @Test
    void missingAuthorizationHeaderShouldThrowUnauthorized() throws Exception {
        Method method = ProductController.class.getMethod("createProduct", ProductCreateRequest.class);
        HandlerMethod handler = new HandlerMethod(new ProductController(null), method);
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThrows(UnauthorizedException.class,
                () -> authInterceptor.preHandle(request, new MockHttpServletResponse(), handler));
    }

    @Test
    void userRoleShouldBeDeniedOnAdminEndpoint() throws Exception {
        User user = createUser(1L, "user@college.edu", RoleName.USER, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        Method method = ProductController.class.getMethod("createProduct", ProductCreateRequest.class);
        HandlerMethod handler = new HandlerMethod(new ProductController(null), method);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + tokenService.generateToken(user));

        assertThrows(ForbiddenException.class,
                () -> authInterceptor.preHandle(request, new MockHttpServletResponse(), handler));
    }

    @Test
    void superAdminShouldBeAllowedOnAdminEndpoint() throws Exception {
        User superAdmin = createUser(2L, "super@college.edu", RoleName.SUPER_ADMIN, true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(superAdmin));

        Method method = ProductController.class.getMethod("createProduct", ProductCreateRequest.class);
        HandlerMethod handler = new HandlerMethod(new ProductController(null), method);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + tokenService.generateToken(superAdmin));

        boolean allowed = authInterceptor.preHandle(request, new MockHttpServletResponse(), handler);
        assertTrue(allowed);
        AuthenticatedUser attr = (AuthenticatedUser) request.getAttribute(AuthenticatedUser.REQUEST_ATTRIBUTE);
        assertEquals(RoleName.SUPER_ADMIN, attr.role());
    }

    @Test
    void adminRoleShouldBeDeniedOnSuperAdminEndpoint() throws Exception {
        User admin = createUser(3L, "admin@college.edu", RoleName.ADMIN, true);
        when(userRepository.findById(3L)).thenReturn(Optional.of(admin));

        Method method = CategoryController.class.getMethod("getAllCategories");
        HandlerMethod handler = new HandlerMethod(new CategoryController(null), method);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + tokenService.generateToken(admin));

        assertThrows(ForbiddenException.class,
                () -> authInterceptor.preHandle(request, new MockHttpServletResponse(), handler));
    }

    @Test
    void disabledUserShouldBeRejectedEvenWithValidToken() throws Exception {
        User disabledAdmin = createUser(4L, "disabled@college.edu", RoleName.ADMIN, false);
        when(userRepository.findById(4L)).thenReturn(Optional.of(disabledAdmin));

        Method method = ProductController.class.getMethod("createProduct", ProductCreateRequest.class);
        HandlerMethod handler = new HandlerMethod(new ProductController(null), method);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + tokenService.generateToken(disabledAdmin));

        assertThrows(ForbiddenException.class,
                () -> authInterceptor.preHandle(request, new MockHttpServletResponse(), handler));
    }

    private User createUser(Long id, String email, RoleName roleName, boolean enabled) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setRole(new Role(roleName, roleName.name()));
        user.setEnabled(enabled);
        return user;
    }
}
