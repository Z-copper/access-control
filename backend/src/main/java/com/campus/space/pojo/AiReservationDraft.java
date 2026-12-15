package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** AI 预约草稿（ai_reservation_draft）：10 分钟有效、不占房，确认后才调用原业务接口。 */
@Data
@TableName("ai_reservation_draft")
public class AiReservationDraft {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long roomTypeId;
    private Long selectedRoomId;
    private LocalDateTime desiredStartAt;
    private LocalDateTime desiredEndAt;
    private String candidatesJson;
    @TableField("request_data")
    private String requestDataJson;
    private String status;
    private LocalDateTime expiresAt;
    private Long confirmedReservationId;
    private Long confirmedGroupApplicationId;
    private LocalDateTime createdAt;
}
