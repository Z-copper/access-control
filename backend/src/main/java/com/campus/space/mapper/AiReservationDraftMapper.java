package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.AiReservationDraft;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** AI 预约草稿数据访问。 */
@Mapper
public interface AiReservationDraftMapper extends BaseMapper<AiReservationDraft> {

    @Select("SELECT * FROM ai_reservation_draft WHERE id = #{id} FOR UPDATE")
    AiReservationDraft selectByIdForUpdate(@Param("id") Long id);
}
