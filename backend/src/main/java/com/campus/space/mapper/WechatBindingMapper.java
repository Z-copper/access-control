package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.WechatBinding;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 微信绑定数据访问。 */
@Mapper
public interface WechatBindingMapper extends BaseMapper<WechatBinding> {

    @Select("SELECT * FROM wechat_binding WHERE app_id = #{appId} AND open_id = #{openId}")
    WechatBinding selectByAppOpenId(@Param("appId") String appId, @Param("openId") String openId);

    @Select("SELECT * FROM wechat_binding WHERE user_id = #{userId}")
    WechatBinding selectByUserId(@Param("userId") Long userId);
}
