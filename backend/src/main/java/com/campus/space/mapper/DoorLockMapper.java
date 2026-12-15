package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.DoorLock;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 门锁数据访问。 */
public interface DoorLockMapper extends BaseMapper<DoorLock> {

    @Select("SELECT * FROM door_lock WHERE id = #{id} FOR UPDATE")
    DoorLock selectByIdForUpdate(@Param("id") Long id);
}
