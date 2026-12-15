package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.WechatBindingTicket;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 微信绑定票据数据访问。 */
@Mapper
public interface WechatBindingTicketMapper extends BaseMapper<WechatBindingTicket> {

    @Select("SELECT * FROM wechat_binding_ticket WHERE ticket_hash = #{hash} FOR UPDATE")
    WechatBindingTicket selectByHashForUpdate(@Param("hash") byte[] hash);

    @Update("UPDATE wechat_binding_ticket SET consumed_at = #{now}, consumed_by = #{userId} "
            + "WHERE id = #{id} AND consumed_at IS NULL AND expires_at > #{now}")
    int consume(@Param("id") Long id, @Param("userId") Long userId, @Param("now") LocalDateTime now);
}
