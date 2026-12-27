package com.example.construction_management.shared.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Vai trò được gọi API này. Đặt ở method thì thay cho khai báo ở class.
 * API không có khai báo nào (kể cả {@link AnyAuthenticated}, {@link PublicEndpoint}) bị từ chối, kể cả với ADMIN.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedRoles {
    RoleName[] value();
}
