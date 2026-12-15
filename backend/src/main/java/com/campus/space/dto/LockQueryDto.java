package com.campus.space.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 门锁分页查询参数。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LockQueryDto extends PageQueryDto {

    private Long buildingId;
}
