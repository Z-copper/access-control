package com.campus.space.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码，与第四阶段接口契约第二节对齐。
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "参数校验失败"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "未登录或登录已失效"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "无权访问该资源"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "资源不存在"),
    CONFLICT(HttpStatus.CONFLICT, "请求与当前状态冲突"),
    DEADLINE_PASSED(HttpStatus.CONFLICT, "已超过允许的操作时限"),
    REVIEW_REQUIRED(HttpStatus.CONFLICT, "该预约需要人工核实"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁或已锁定"),
    DEPENDENCY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "依赖服务不可用"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
