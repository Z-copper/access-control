package com.campus.space.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页结果，沿用参考项目的 total/rows 约定。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PageData", description = "分页结果")
public class PageData<T> {

    @Schema(description = "总记录数")
    private long total;

    @Schema(description = "当前页数据")
    private List<T> rows;
}
