package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.AdminBuildingsDto;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.dto.UserCreateDto;
import com.campus.space.dto.UserQueryDto;
import com.campus.space.dto.UserRolesDto;
import com.campus.space.dto.UserStatusDto;
import com.campus.space.vo.BuildingVo;
import com.campus.space.vo.RoleVo;
import com.campus.space.vo.UserBuildingsVo;
import com.campus.space.vo.UserCreatedVo;
import com.campus.space.vo.UserRolesVo;
import com.campus.space.vo.UserSummaryVo;

import java.util.List;

/** 系统管理员用户管理：账号、角色与楼栋范围。 */
public interface UserAdminService {

    PageData<UserSummaryVo> list(UserQueryDto query);

    UserCreatedVo create(UserCreateDto dto);

    UserCreatedVo updateStatus(Long userId, UserStatusDto dto);

    UserRolesVo replaceRoles(Long userId, UserRolesDto dto);

    UserBuildingsVo getBuildings(Long userId);

    UserBuildingsVo replaceBuildings(Long userId, AdminBuildingsDto dto);

    List<RoleVo> listRoles();

    PageData<BuildingVo> listBuildings(PageQueryDto query);
}
