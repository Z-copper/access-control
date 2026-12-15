package com.campus.space.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 团体申请分页查询。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GroupApplicationQueryDto extends PageQueryDto {

    @Pattern(regexp = "PENDING|APPROVED|REJECTED|WITHDRAWN|CANCELLED|COMPLETED",
            message = "status 取值不合法")
    private String status;
}
