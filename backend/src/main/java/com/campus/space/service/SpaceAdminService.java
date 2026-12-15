package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.BuildingCreateDto;
import com.campus.space.dto.ExceptionQueryDto;
import com.campus.space.dto.LockBindingDto;
import com.campus.space.dto.LockCreateDto;
import com.campus.space.dto.LockQueryDto;
import com.campus.space.dto.LockStatusDto;
import com.campus.space.dto.OpeningRulesDto;
import com.campus.space.dto.RoomCreateDto;
import com.campus.space.dto.RoomExceptionCreateDto;
import com.campus.space.dto.RoomExceptionRevokeDto;
import com.campus.space.dto.RoomQueryDto;
import com.campus.space.dto.RoomUpdateDto;
import com.campus.space.vo.BuildingCreatedVo;
import com.campus.space.vo.ExceptionVo;
import com.campus.space.vo.LockCreatedVo;
import com.campus.space.vo.LockVo;
import com.campus.space.vo.OpeningRulesVo;
import com.campus.space.vo.RoomSummaryVo;

/** 空间资源管理：楼栋、房间、门锁、开放规则与例外。 */
public interface SpaceAdminService {

    BuildingCreatedVo createBuilding(BuildingCreateDto dto);

    PageData<RoomSummaryVo> listRooms(RoomQueryDto query);

    RoomSummaryVo getRoom(Long roomId);

    RoomSummaryVo createRoom(RoomCreateDto dto);

    RoomSummaryVo updateRoom(Long roomId, RoomUpdateDto dto);

    PageData<LockVo> listLocks(LockQueryDto query);

    LockCreatedVo createLock(LockCreateDto dto);

    LockVo bindLock(Long lockId, LockBindingDto dto);

    LockVo updateLockStatus(Long lockId, LockStatusDto dto);

    OpeningRulesVo getOpeningRules(Long roomId);

    OpeningRulesVo replaceOpeningRules(Long roomId, OpeningRulesDto dto);

    PageData<ExceptionVo> listExceptions(Long roomId, ExceptionQueryDto query);

    ExceptionVo createException(Long roomId, RoomExceptionCreateDto dto);

    ExceptionVo revokeException(Long exceptionId, RoomExceptionRevokeDto dto);
}
