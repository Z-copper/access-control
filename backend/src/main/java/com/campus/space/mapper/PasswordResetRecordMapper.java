package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 密码重置审计写入，不保存密码。 */
@Mapper
public interface PasswordResetRecordMapper {

    @Insert("INSERT INTO password_reset_record (reservation_id, operator_id, new_password_version, reason) "
            + "VALUES (#{reservationId}, #{operatorId}, #{newPasswordVersion}, #{reason})")
    int insert(@Param("reservationId") Long reservationId, @Param("operatorId") Long operatorId,
               @Param("newPasswordVersion") Integer newPasswordVersion, @Param("reason") String reason);
}
