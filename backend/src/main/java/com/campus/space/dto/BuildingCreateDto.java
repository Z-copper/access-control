package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新建楼栋。 */
@Data
public class BuildingCreateDto {

    @NotBlank(message = "buildingCode 不能为空")
    @Size(max = 32, message = "buildingCode 不能超过 32 个字符")
    private String buildingCode;

    @NotBlank(message = "buildingName 不能为空")
    @Size(max = 100, message = "buildingName 不能超过 100 个字符")
    private String buildingName;
}
