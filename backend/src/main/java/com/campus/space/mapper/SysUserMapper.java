package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.SysUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 用户数据访问。 */
public interface SysUserMapper extends BaseMapper<SysUser> {

    /** 创建预约时按统一锁顺序锁定用户行（用于本人冲突与每日次数串行化）。 */
    @Select("SELECT * FROM sys_user WHERE id = #{id} FOR UPDATE")
    SysUser selectByIdForUpdate(@Param("id") Long id);
}
