package com.campus.space.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 预约复核分页查询。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ReviewQueryDto extends PageQueryDto {

    @Pattern(regexp = "OPEN|RESOLVED", message = "status 取值不合法")
    private String status;
}
