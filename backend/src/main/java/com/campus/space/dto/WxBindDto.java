package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 微信绑定账号：绑定票据 + 学号/用户名与密码（仅校验，不保存密码）。 */
@Data
public class WxBindDto {

    @NotBlank(message = "bindingTicket 不能为空")
    @Size(max = 128, message = "bindingTicket 过长")
    private String bindingTicket;

    @NotBlank(message = "username 不能为空")
    @Size(max = 64, message = "username 过长")
    private String username;

    @NotBlank(message = "password 不能为空")
    @Size(max = 128, message = "password 过长")
    private String password;
}
