package com.campus.space.service;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.pojo.Room;
import com.campus.space.security.LoginUser;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理员楼栋范围校验：系统管理员不受限；房间管理员只能操作 admin_building 中授权的楼栋。
 * 前端隐藏菜单不能替代这里；所有管理接口在服务层调用本类做最终校验。
 */
@Service
public class AccessScopeService {

    private final AdminBuildingMapper adminBuildingMapper;

    public AccessScopeService(AdminBuildingMapper adminBuildingMapper) {
        this.adminBuildingMapper = adminBuildingMapper;
    }

    public boolean isSystemAdmin(LoginUser user) {
        return user.hasRole("SYSTEM_ADMIN");
    }

    /** 是否受楼栋范围限制（拥有房间管理员角色且不是系统管理员）。 */
    public boolean isScoped(LoginUser user) {
        return user.hasRole("ROOM_ADMIN") && !isSystemAdmin(user);
    }

    public List<Long> manageableBuildingIds(LoginUser user) {
        return adminBuildingMapper.selectBuildingIds(user.getUserId());
    }

    public boolean canManageBuilding(LoginUser user, Long buildingId) {
        if (isSystemAdmin(user)) {
            return true;
        }
        return isScoped(user) && buildingId != null && manageableBuildingIds(user).contains(buildingId);
    }

    public void requireBuildingManageable(LoginUser user, Long buildingId) {
        if (!canManageBuilding(user, buildingId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权管理该楼栋或房间");
        }
    }

    public void requireRoomManageable(LoginUser user, Room room) {
        requireBuildingManageable(user, room.getBuildingId());
    }
}
