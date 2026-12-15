package com.campus.space.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 修改房间（房间类型与编号不可变更）。 */
@Data
public class RoomUpdateDto {

    @NotBlank(message = "roomName 不能为空")
    @Size(max = 100, message = "roomName 不能超过 100 个字符")
    private String roomName;

    @NotNull(message = "capacity 不能为空")
    @Min(value = 1, message = "capacity 至少为 1")
    @Max(value = 65535, message = "capacity 过大")
    private Integer capacity;

    @NotBlank(message = "status 不能为空")
    @Pattern(regexp = "OPEN|CLOSED|MAINTENANCE", message = "status 只能为 OPEN、CLOSED 或 MAINTENANCE")
    private String status;
}
