package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** 开放规则列表。 */
@Data
@AllArgsConstructor
public class OpeningRulesVo {

    private List<RuleItemVo> rules;
}
