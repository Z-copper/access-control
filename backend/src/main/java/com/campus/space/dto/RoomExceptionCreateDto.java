package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 新建房间开放例外。 */
@Data
public class RoomExceptionCreateDto {

    @NotNull(message = "startAt 不能为空")
    private LocalDateTime startAt;

    @NotNull(message = "endAt 不能为空")
    private LocalDateTime endAt;

    @NotBlank(message = "type 不能为空")
    @Pattern(regexp = "OPEN|CLOSED", message = "type 只能为 OPEN 或 CLOSED")
    private String type;

    @NotBlank(message = "reason 不能为空")
    @Size(max = 255, message = "reason 不能超过 255 个字符")
    private String reason;
}
