package com.campus.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 按完整列表替换管理员楼栋范围。 */
@Data
public class AdminBuildingsDto {

    @NotNull(message = "buildingIds 不能为空")
    private List<Long> buildingIds;
}
