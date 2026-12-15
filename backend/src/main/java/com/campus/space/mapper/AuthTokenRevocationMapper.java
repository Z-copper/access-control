package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 令牌撤销记录（auth_token_revocation），只保存 jti 与过期时间。 */
@Mapper
public interface AuthTokenRevocationMapper {

    @Select("SELECT COUNT(1) FROM auth_token_revocation WHERE jti = #{jti}")
    int countByJti(@Param("jti") String jti);

    @Insert("INSERT INTO auth_token_revocation (jti, user_id, expires_at) "
            + "VALUES (#{jti}, #{userId}, #{expiresAt})")
    int insert(@Param("jti") String jti, @Param("userId") Long userId,
               @Param("expiresAt") LocalDateTime expiresAt);
}
