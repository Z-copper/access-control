package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 微信小程序登录：一次性 wx.login code。 */
@Data
public class WxLoginDto {

    @NotBlank(message = "code 不能为空")
    @Size(max = 128, message = "code 过长")
    private String code;
}
