package com.campus.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 本人撤回/取消团体申请。 */
@Data
public class GroupCancelDto {

    @Size(max = 500, message = "reason 不能超过 500 个字符")
    private String reason;
}
