package com.campus.space.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 房间分页查询参数。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RoomQueryDto extends PageQueryDto {

    private Long buildingId;

    @Pattern(regexp = "STUDY|ACTIVITY", message = "roomType 只能为 STUDY 或 ACTIVITY")
    private String roomType;
}
