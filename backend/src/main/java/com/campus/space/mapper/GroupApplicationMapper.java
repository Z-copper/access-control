package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.GroupApplication;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 团体申请数据访问。 */
@Mapper
public interface GroupApplicationMapper extends BaseMapper<GroupApplication> {

    @Select("SELECT * FROM group_application WHERE id = #{id} FOR UPDATE")
    GroupApplication selectByIdForUpdate(@Param("id") Long id);

    /** 按使用日统计申请人活动室占用次数（待审核/已通过/已完成）；驳回、撤回、取消不计。 */
    @Select("<script>SELECT COUNT(1) FROM group_application g JOIN room r ON r.id = g.room_id "
            + "WHERE g.applicant_id = #{userId} AND r.room_type_id = #{roomTypeId} "
            + "AND g.status IN ('PENDING','APPROVED','COMPLETED') "
            + "AND g.start_at &gt;= #{dayStart} AND g.start_at &lt; #{dayEnd} "
            + "<if test='excludeId != null'> AND g.id &lt;&gt; #{excludeId}</if></script>")
    long countDailyUsage(@Param("userId") Long userId, @Param("roomTypeId") Long roomTypeId,
                         @Param("dayStart") LocalDateTime dayStart, @Param("dayEnd") LocalDateTime dayEnd,
                         @Param("excludeId") Long excludeId);

    /** 申请人自己的活动室申请时间重叠（待审核/已通过）。 */
    @Select("<script>SELECT COUNT(1) FROM group_application WHERE applicant_id = #{userId} "
            + "AND status IN ('PENDING','APPROVED') "
            + "AND start_at &lt; #{endAt} AND end_at &gt; #{startAt} "
            + "<if test='excludeId != null'> AND id &lt;&gt; #{excludeId}</if></script>")
    long countUserOverlap(@Param("userId") Long userId, @Param("startAt") LocalDateTime startAt,
                          @Param("endAt") LocalDateTime endAt, @Param("excludeId") Long excludeId);
}
