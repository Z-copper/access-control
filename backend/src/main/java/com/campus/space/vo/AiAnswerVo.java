package com.campus.space.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** AI 只读咨询回答：来源、查询时间、分页条目与是否降级（模型不可用时的系统查询结果）。 */
@Data
public class AiAnswerVo {

    private String answer;
    private String source;
    private LocalDateTime queriedAt;
    private List<Map<String, Object>> items;
    private boolean degraded;
}
