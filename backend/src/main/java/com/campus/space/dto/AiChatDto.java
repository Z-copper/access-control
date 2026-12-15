package com.campus.space.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** AI 只读咨询请求。 */
@Data
public class AiChatDto {

    @NotBlank(message = "message 不能为空")
    @Size(max = 2000, message = "message 不能超过 2000 个字符")
    private String message;

    @Pattern(regexp = "RULES|MY_RESERVATIONS|MY_VIOLATIONS", message = "intent 取值不合法")
    private String intent;

    @Min(value = 1, message = "page 至少为 1")
    private Integer page;

    @Min(value = 1, message = "pageSize 至少为 1")
    @Max(value = 50, message = "pageSize 最多为 50")
    private Integer pageSize;
}
