package com.campus.space.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalTime;
import java.util.List;

/** 按完整集合替换房间开放规则。 */
@Data
public class OpeningRulesDto {

    @NotNull(message = "rules 不能为空")
    private List<@Valid RuleItem> rules;

    /** 单条规则。 */
    @Data
    public static class RuleItem {

        @NotNull(message = "weekday 不能为空")
        @Min(value = 1, message = "weekday 范围 1—7")
        @Max(value = 7, message = "weekday 范围 1—7")
        private Integer weekday;

        @NotNull(message = "startTime 不能为空")
        private LocalTime startTime;

        @NotNull(message = "endTime 不能为空")
        private LocalTime endTime;

        @NotBlank(message = "status 不能为空")
        @Pattern(regexp = "ENABLED|DISABLED", message = "status 只能为 ENABLED 或 DISABLED")
        private String status;
    }
}
