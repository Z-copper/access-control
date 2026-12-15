package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

/** 本人信息。 */
@Data
public class MeVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String username;
    private String displayName;
    private List<String> roles;
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> buildingIds;
}
