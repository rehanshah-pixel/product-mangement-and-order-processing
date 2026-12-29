package com.college.productmanagement.config;

import com.college.productmanagement.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static AuthenticatedUser get(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthenticatedUser.REQUEST_ATTRIBUTE);
        if (attr instanceof AuthenticatedUser user) {
            return user;
        }
        throw new UnauthorizedException("User is not authenticated");
    }
}
