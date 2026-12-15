package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.dto.LoginDto;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.mapper.AuthTokenRevocationMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.SysUserRoleMapper;
import com.campus.space.pojo.SysUser;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.JwtService;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AuthService;
import com.campus.space.vo.LoginVo;
import com.campus.space.vo.MeVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 认证服务实现。密码只在内存中比对 BCrypt 哈希，不写日志、不落库明文。 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final AdminBuildingMapper adminBuildingMapper;
    private final AuthTokenRevocationMapper revocationMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(SysUserMapper userMapper, SysUserRoleMapper userRoleMapper,
                           AdminBuildingMapper adminBuildingMapper,
                           AuthTokenRevocationMapper revocationMapper,
                           PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.adminBuildingMapper = adminBuildingMapper;
        this.revocationMapper = revocationMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    public LoginVo login(LoginDto dto) {
        SysUser user = userMapper.selectOne(new QueryWrapper<SysUser>()
                .eq("username", dto.getUsername().trim()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPasswordHash())) {
            log.info("登录失败：用户名或密码错误");
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
        }
        if (!"ENABLED".equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已停用，请联系管理员");
        }
        List<String> roles = userRoleMapper.selectRoleCodes(user.getId());
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        JwtService.IssuedToken issued = jwtService.issue(user.getId(), user.getUsername(), roles, tokenVersion);
        log.info("登录成功: userId={}, roles={}", user.getId(), roles);
        return new LoginVo(issued.token(), issued.expiresAt(),
                new LoginVo.UserBrief(user.getId(), user.getDisplayName(), roles));
    }

    @Override
    @Transactional
    public void logout() {
        LoginUser current = CurrentUser.get();
        revocationMapper.insert(current.getJti(), current.getUserId(),
                current.getTokenExpiresAt() == null ? java.time.LocalDateTime.now().plusHours(2)
                        : current.getTokenExpiresAt());
    }

    @Override
    public MeVo me() {
        LoginUser current = CurrentUser.get();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        MeVo vo = new MeVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setDisplayName(user.getDisplayName());
        vo.setRoles(userRoleMapper.selectRoleCodes(user.getId()));
        vo.setBuildingIds(adminBuildingMapper.selectBuildingIds(user.getId()));
        return vo;
    }
}
