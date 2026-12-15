package com.campus.space.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 分页查询参数，默认第 1 页、每页 20 条，单页上限 100（与接口契约一致）。
 */
@Data
@Schema(name = "PageQueryDto", description = "分页查询参数")
public class PageQueryDto {

    @Min(value = 1, message = "page 必须大于等于 1")
    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Min(value = 1, message = "pageSize 必须大于等于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    @Schema(description = "每页条数，1—100", example = "20")
    private int pageSize = 20;
}
