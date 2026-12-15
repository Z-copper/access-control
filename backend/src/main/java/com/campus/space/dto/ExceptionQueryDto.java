package com.campus.space.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 房间例外分页查询参数（按生效区间过滤）。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ExceptionQueryDto extends PageQueryDto {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
}
