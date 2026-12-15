package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 开锁结果回执。 */
@Data
public class UnlockResultDto {

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 不能超过 64 个字符")
    private String requestId;

    @NotBlank(message = "result 不能为空")
    @Pattern(regexp = "SUCCESS|FAILED", message = "result 只能为 SUCCESS 或 FAILED")
    private String result;
}
