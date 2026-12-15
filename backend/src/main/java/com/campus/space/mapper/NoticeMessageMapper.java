package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 站内通知写入（幂等键唯一）。 */
@Mapper
public interface NoticeMessageMapper {

    @Insert("INSERT INTO notice_message (recipient_id, idempotency_key, message_type, reservation_id, message_text) "
            + "VALUES (#{recipientId}, #{idempotencyKey}, #{messageType}, #{reservationId}, #{messageText})")
    int insert(@Param("recipientId") Long recipientId, @Param("idempotencyKey") String idempotencyKey,
               @Param("messageType") String messageType, @Param("reservationId") Long reservationId,
               @Param("messageText") String messageText);
}
