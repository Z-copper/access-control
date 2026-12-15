package com.campus.space.service;

import com.campus.space.dto.LoginDto;
import com.campus.space.vo.LoginVo;
import com.campus.space.vo.MeVo;

/** 登录、退出与本人信息。 */
public interface AuthService {

    LoginVo login(LoginDto dto);

    void logout();

    MeVo me();
}
