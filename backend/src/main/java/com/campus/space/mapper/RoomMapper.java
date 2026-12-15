package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.Room;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 房间数据访问。 */
public interface RoomMapper extends BaseMapper<Room> {

    /** 创建预约时按统一锁顺序锁定房间行。 */
    @Select("SELECT * FROM room WHERE id = #{id} FOR UPDATE")
    Room selectByIdForUpdate(@Param("id") Long id);
}
