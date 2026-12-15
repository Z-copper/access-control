package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 微信账号绑定（wechat_binding）：一个用户一个绑定，一个 openid 只能绑定一个用户。 */
@Data
@TableName("wechat_binding")
public class WechatBinding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String appId;
    private String openId;
    private LocalDateTime boundAt;
}
