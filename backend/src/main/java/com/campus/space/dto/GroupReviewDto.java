package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 审核活动室申请。 */
@Data
public class GroupReviewDto {

    @NotBlank(message = "decision 不能为空")
    @Pattern(regexp = "APPROVE|REJECT", message = "decision 只能为 APPROVE 或 REJECT")
    private String decision;

    @Size(max = 500, message = "comment 不能超过 500 个字符")
    private String comment;
}
