package com.campus.space.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 统一响应结构。
 *
 * <p>沿用参考项目 qk-parent 的 code/msg/data 约定：成功 code=1，失败 code=0。
 * 与第四阶段契约的差异：errorCode 与 traceId 提升到顶层，data 只承载业务数据，
 * 避免成功与失败时 data 语义不一致（已记录在第五阶段说明中，可回退）。</p>
 */
@Data
@Schema(name = "Result", description = "统一响应结构")
public class Result<T> {

    /** 成功业务码。 */
    public static final int SUCCESS_CODE = 1;
    /** 失败业务码。 */
    public static final int ERROR_CODE = 0;

    @Schema(description = "业务码：1成功，0失败", example = "1")
    private int code;

    @Schema(description = "提示信息", example = "success")
    private String msg;

    @Schema(description = "业务数据，失败时为 null")
    private T data;

    @Schema(description = "失败时的业务错误码，成功时为 null", example = "VALIDATION_ERROR")
    private String errorCode;

    @Schema(description = "请求追踪标识")
    private String traceId;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> result = new Result<>();
        result.code = SUCCESS_CODE;
        result.msg = "success";
        result.data = data;
        result.traceId = TraceContext.currentTraceId();
        return result;
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String msg) {
        Result<T> result = new Result<>();
        result.code = ERROR_CODE;
        result.msg = msg == null || msg.isBlank() ? errorCode.getDefaultMessage() : msg;
        result.errorCode = errorCode.name();
        result.traceId = TraceContext.currentTraceId();
        return result;
    }
}
