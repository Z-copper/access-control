package com.campus.space.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 管理员楼栋范围（admin_building）。 */
@Mapper
public interface AdminBuildingMapper {

    @Select("SELECT building_id FROM admin_building WHERE user_id = #{userId} ORDER BY building_id")
    List<Long> selectBuildingIds(@Param("userId") Long userId);

    @Delete("DELETE FROM admin_building WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    @Insert("INSERT INTO admin_building (user_id, building_id) VALUES (#{userId}, #{buildingId})")
    int insert(@Param("userId") Long userId, @Param("buildingId") Long buildingId);
}
