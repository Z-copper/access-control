package com.campus.space.config;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.mapper.SysRoleMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.SysUserRoleMapper;
import com.campus.space.pojo.SysRole;
import com.campus.space.pojo.SysUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 本地/首次部署引导：仅当环境变量 CAMPUS_BOOTSTRAP_ADMIN_PASSWORD 提供且 admin 账号不存在时，
 * 创建系统管理员 admin。未提供该变量时不做任何事；密码只保存哈希。
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final String adminPassword;

    public AdminBootstrap(SysUserMapper userMapper, SysRoleMapper roleMapper,
                          SysUserRoleMapper userRoleMapper, PasswordEncoder passwordEncoder,
                          @Value("${campus.bootstrap.admin-password:}") String adminPassword) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        if (userMapper.selectCount(new QueryWrapper<SysUser>().eq("username", "admin")) > 0) {
            return;
        }
        SysRole adminRole = roleMapper.selectOne(new QueryWrapper<SysRole>()
                .eq("role_code", "SYSTEM_ADMIN").eq("status", "ENABLED"));
        if (adminRole == null) {
            log.warn("引导创建系统管理员失败：缺少 SYSTEM_ADMIN 角色");
            return;
        }
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setDisplayName("系统管理员");
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setStatus("ENABLED");
        admin.setTokenVersion(0L);
        userMapper.insert(admin);
        userRoleMapper.insert(admin.getId(), adminRole.getId());
        log.info("已引导创建系统管理员 admin（密码来自 CAMPUS_BOOTSTRAP_ADMIN_PASSWORD，未输出取值）");
    }
}
