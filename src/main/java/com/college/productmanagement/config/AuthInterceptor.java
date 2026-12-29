package com.college.productmanagement.config;

import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.ForbiddenException;
import com.college.productmanagement.exception.UnauthorizedException;
import com.college.productmanagement.repository.UserRepository;
import com.college.productmanagement.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public AuthInterceptor(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            throw new UnauthorizedException("Missing or invalid Authorization header. Expected 'Bearer <token>'");
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        AuthenticatedUser tokenUser = tokenService.validateAndParseToken(token);

        // Reload user to ensure account is still enabled and reflect latest role changes immediately
        User dbUser = userRepository.findById(tokenUser.userId())
                .orElseThrow(() -> new UnauthorizedException("User account no longer exists"));
        if (!dbUser.isEnabled()) {
            throw new ForbiddenException("Your account has been disabled. Please contact SUPER_ADMIN.");
        }

        RoleName currentRole = dbUser.getRole().getName();
        RoleName[] allowedRoles = requireRole.value();
        if (allowedRoles.length > 0 && Arrays.stream(allowedRoles).noneMatch(role -> role == currentRole)) {
            throw new ForbiddenException(
                    "Access denied. Required role(s): " + Arrays.toString(allowedRoles)
                            + ", current role: " + currentRole
            );
        }

        AuthenticatedUser authenticatedUser = new AuthenticatedUser(dbUser.getId(), dbUser.getEmail(), currentRole);
        request.setAttribute(AuthenticatedUser.REQUEST_ATTRIBUTE, authenticatedUser);
        return true;
    }
}
