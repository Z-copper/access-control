package com.campus.space.security;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** 读取当前登录用户；未登录时抛出 401。 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static LoginUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser user) {
            return user;
        }
        throw new BusinessException(ErrorCode.UNAUTHENTICATED);
    }
}
