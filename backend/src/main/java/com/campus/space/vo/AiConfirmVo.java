package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** AI 草稿确认结果。 */
@Data
@AllArgsConstructor
public class AiConfirmVo {

    private String resultType;
    private String resultId;
    private String status;
}
