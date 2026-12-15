package com.campus.space.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新建房间。 */
@Data
public class RoomCreateDto {

    @NotNull(message = "buildingId 不能为空")
    private Long buildingId;

    @NotBlank(message = "roomType 不能为空")
    @Pattern(regexp = "STUDY|ACTIVITY", message = "roomType 只能为 STUDY 或 ACTIVITY")
    private String roomType;

    @NotBlank(message = "roomCode 不能为空")
    @Size(max = 32, message = "roomCode 不能超过 32 个字符")
    private String roomCode;

    @NotBlank(message = "roomName 不能为空")
    @Size(max = 100, message = "roomName 不能超过 100 个字符")
    private String roomName;

    @NotNull(message = "capacity 不能为空")
    @Min(value = 1, message = "capacity 至少为 1")
    @Max(value = 65535, message = "capacity 过大")
    private Integer capacity;
}
