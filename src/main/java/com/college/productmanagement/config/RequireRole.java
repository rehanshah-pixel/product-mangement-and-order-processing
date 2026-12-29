package com.college.productmanagement.config;

import com.college.productmanagement.entity.enums.RoleName;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller class or handler method as requiring an authenticated user
 * whose role matches one of the specified roles.
 * If value() is empty, any authenticated user is allowed.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    RoleName[] value() default {};
}
