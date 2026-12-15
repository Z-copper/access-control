package com.campus.space.dto;

import lombok.Data;

/** 门锁绑定：roomId 为 null 表示解绑。 */
@Data
public class LockBindingDto {

    private Long roomId;
}
