package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.dto.AdminBuildingsDto;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.dto.UserCreateDto;
import com.campus.space.dto.UserQueryDto;
import com.campus.space.dto.UserRolesDto;
import com.campus.space.dto.UserStatusDto;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.SysRoleMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.SysUserRoleMapper;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.SysRole;
import com.campus.space.pojo.SysUser;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.UserAdminService;
import com.campus.space.vo.BuildingVo;
import com.campus.space.vo.RoleVo;
import com.campus.space.vo.UserBuildingsVo;
import com.campus.space.vo.UserCreatedVo;
import com.campus.space.vo.UserRolesVo;
import com.campus.space.vo.UserSummaryVo;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 用户管理实现。 */
@Service
public class UserAdminServiceImpl implements UserAdminService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final AdminBuildingMapper adminBuildingMapper;
    private final BuildingMapper buildingMapper;
    private final PasswordEncoder passwordEncoder;

    public UserAdminServiceImpl(SysUserMapper userMapper, SysRoleMapper roleMapper,
                                SysUserRoleMapper userRoleMapper, AdminBuildingMapper adminBuildingMapper,
                                BuildingMapper buildingMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.adminBuildingMapper = adminBuildingMapper;
        this.buildingMapper = buildingMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public PageData<UserSummaryVo> list(UserQueryDto query) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        if (query.getUsername() != null && !query.getUsername().isBlank()) {
            wrapper.like("username", query.getUsername().trim());
        }
        wrapper.orderByAsc("id");
        Page<SysUser> page = userMapper.selectPage(
                new Page<>(query.getPage(), query.getPageSize()), wrapper);
        List<UserSummaryVo> rows = page.getRecords().stream().map(this::toSummary).toList();
        return new PageData<>(page.getTotal(), rows);
    }

    @Override
    @Transactional
    public UserCreatedVo create(UserCreateDto dto) {
        String username = dto.getUsername().trim();
        if (userMapper.selectCount(new QueryWrapper<SysUser>().eq("username", username)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }
        if (dto.getStudentNumber() != null && !dto.getStudentNumber().isBlank()) {
            if (userMapper.selectCount(new QueryWrapper<SysUser>()
                    .eq("student_number", dto.getStudentNumber().trim())) > 0) {
                throw new BusinessException(ErrorCode.CONFLICT, "学号已存在");
            }
        }
        List<SysRole> roles = validateRoles(dto.getRoleCodes());
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setDisplayName(dto.getDisplayName().trim());
        user.setStudentNumber(dto.getStudentNumber() == null || dto.getStudentNumber().isBlank()
                ? null : dto.getStudentNumber().trim());
        user.setPasswordHash(passwordEncoder.encode(dto.getInitialPassword()));
        user.setStatus("ENABLED");
        user.setTokenVersion(0L);
        userMapper.insert(user);
        for (SysRole role : roles) {
            userRoleMapper.insert(user.getId(), role.getId());
        }
        return new UserCreatedVo(user.getId(), user.getStatus());
    }

    @Override
    @Transactional
    public UserCreatedVo updateStatus(Long userId, UserStatusDto dto) {
        SysUser user = requireUser(userId);
        if (dto.getStatus().equals(user.getStatus())) {
            return new UserCreatedVo(user.getId(), user.getStatus());
        }
        userMapper.update(null, new UpdateWrapper<SysUser>()
                .eq("id", userId)
                .set("status", dto.getStatus())
                .setSql("token_version = token_version + 1"));
        return new UserCreatedVo(userId, dto.getStatus());
    }

    @Override
    @Transactional
    public UserRolesVo replaceRoles(Long userId, UserRolesDto dto) {
        requireUser(userId);
        List<SysRole> roles = validateRoles(dto.getRoleCodes());
        userRoleMapper.deleteByUserId(userId);
        for (SysRole role : roles) {
            userRoleMapper.insert(userId, role.getId());
        }
        return new UserRolesVo(userId, roles.stream().map(SysRole::getRoleCode).toList());
    }

    @Override
    public UserBuildingsVo getBuildings(Long userId) {
        requireUser(userId);
        List<String> ids = adminBuildingMapper.selectBuildingIds(userId).stream()
                .map(String::valueOf).toList();
        return new UserBuildingsVo(userId, ids);
    }

    @Override
    @Transactional
    public UserBuildingsVo replaceBuildings(Long userId, AdminBuildingsDto dto) {
        requireUser(userId);
        List<String> roleCodes = userRoleMapper.selectRoleCodes(userId);
        if (!roleCodes.contains("ROOM_ADMIN")) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "仅房间管理员可设置楼栋范围");
        }
        List<Long> buildingIds = dto.getBuildingIds().stream().distinct().toList();
        if (!buildingIds.isEmpty()) {
            long exists = buildingMapper.selectCount(new QueryWrapper<Building>().in("id", buildingIds));
            if (exists != buildingIds.size()) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "楼栋不存在");
            }
        }
        adminBuildingMapper.deleteByUserId(userId);
        for (Long buildingId : buildingIds) {
            adminBuildingMapper.insert(userId, buildingId);
        }
        return new UserBuildingsVo(userId, buildingIds.stream().map(String::valueOf).toList());
    }

    @Override
    public List<RoleVo> listRoles() {
        return roleMapper.selectList(new QueryWrapper<SysRole>().orderByAsc("id")).stream()
                .map(role -> new RoleVo(role.getRoleCode(), role.getRoleName(), role.getStatus()))
                .toList();
    }

    @Override
    public PageData<BuildingVo> listBuildings(PageQueryDto query) {
        LoginUser current = CurrentUser.get();
        Page<Building> page;
        QueryWrapper<Building> wrapper = new QueryWrapper<Building>().orderByAsc("id");
        if (!current.hasRole("SYSTEM_ADMIN")) {
            List<Long> allowed = adminBuildingMapper.selectBuildingIds(current.getUserId());
            if (allowed.isEmpty()) {
                return new PageData<>(0, List.of());
            }
            wrapper.in("id", allowed);
        }
        page = buildingMapper.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
        List<BuildingVo> rows = page.getRecords().stream().map(building -> {
            BuildingVo vo = new BuildingVo();
            vo.setId(building.getId());
            vo.setCode(building.getBuildingCode());
            vo.setName(building.getBuildingName());
            vo.setStatus(building.getStatus());
            return vo;
        }).toList();
        return new PageData<>(page.getTotal(), rows);
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private List<SysRole> validateRoles(List<String> roleCodes) {
        List<String> distinct = new ArrayList<>(new LinkedHashSet<>(roleCodes));
        if (distinct.isEmpty()) {
            return List.of();
        }
        List<SysRole> roles = roleMapper.selectList(new QueryWrapper<SysRole>()
                .in("role_code", distinct).eq("status", "ENABLED"));
        if (roles.size() != distinct.size()) {
            Map<String, Boolean> found = roles.stream()
                    .collect(Collectors.toMap(SysRole::getRoleCode, r -> true, (a, b) -> a));
            List<String> missing = distinct.stream().filter(code -> !found.containsKey(code)).toList();
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "角色不存在或已停用: " + String.join(", ", missing));
        }
        Map<String, SysRole> byCode = roles.stream()
                .collect(Collectors.toMap(SysRole::getRoleCode, Function.identity()));
        return distinct.stream().map(byCode::get).toList();
    }

    private UserSummaryVo toSummary(SysUser user) {
        UserSummaryVo vo = new UserSummaryVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setDisplayName(user.getDisplayName());
        vo.setStudentNumber(user.getStudentNumber());
        vo.setStatus(user.getStatus());
        vo.setRoles(userRoleMapper.selectRoleCodes(user.getId()));
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
