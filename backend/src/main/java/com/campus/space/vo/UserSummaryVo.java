package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 管理端用户列表项（不含任何凭据）。 */
@Data
public class UserSummaryVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String username;
    private String displayName;
    private String studentNumber;
    private String status;
    private List<String> roles;
    private LocalDateTime createdAt;
}
