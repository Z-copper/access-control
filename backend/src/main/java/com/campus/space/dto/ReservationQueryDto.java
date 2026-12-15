package com.campus.space.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 本人预约分页查询。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ReservationQueryDto extends PageQueryDto {

    @Pattern(regexp = "PENDING|IN_USE|COMPLETED|CANCELLED|NO_SHOW|REVIEW",
            message = "status 取值不合法")
    private String status;
}
