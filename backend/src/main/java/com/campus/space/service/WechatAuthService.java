package com.campus.space.service;

import com.campus.space.dto.WxBindDto;
import com.campus.space.dto.WxLoginDto;
import com.campus.space.vo.WxBindVo;
import com.campus.space.vo.WxLoginVo;

/** 微信小程序登录与账号绑定。 */
public interface WechatAuthService {

    WxLoginVo wxLogin(WxLoginDto dto);

    WxBindVo wxBind(WxBindDto dto);
}
