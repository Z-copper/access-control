package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.AccessRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 设备验证请求数据访问。 */
@Mapper
public interface AccessRequestMapper extends BaseMapper<AccessRequest> {

    @Select("SELECT * FROM access_request WHERE device_id = #{deviceId} "
            + "AND external_request_id = #{requestId}")
    AccessRequest selectByDeviceRequest(@Param("deviceId") Long deviceId,
                                        @Param("requestId") String requestId);

    @Select("SELECT id, device_id, room_id, external_request_id, reservation_id, verification_at, expires_at, "
            + "receipt_received_at, completed_at, status, denial_reason, request_fingerprint, fingerprint_key_version "
            + "FROM access_request WHERE device_id = #{deviceId} AND external_request_id = #{requestId} FOR UPDATE")
    AccessRequest selectByDeviceRequestForUpdate(@Param("deviceId") Long deviceId,
                                                 @Param("requestId") String requestId);

    @Select("SELECT * FROM access_request WHERE id = #{id} FOR UPDATE")
    AccessRequest selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM access_request WHERE reservation_id = #{reservationId} "
            + "AND status = 'PENDING' AND expires_at > #{now}")
    long countValidPending(@Param("reservationId") Long reservationId, @Param("now") LocalDateTime now);
}
