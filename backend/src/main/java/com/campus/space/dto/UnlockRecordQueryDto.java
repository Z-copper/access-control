package com.campus.space.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 开锁记录分页查询。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UnlockRecordQueryDto extends PageQueryDto {

    private Long reservationId;
}
