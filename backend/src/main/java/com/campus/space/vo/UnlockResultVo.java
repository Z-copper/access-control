package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 回执处理结果。 */
@Data
@AllArgsConstructor
public class UnlockResultVo {

    private String requestId;
    private String processingStatus;
}
