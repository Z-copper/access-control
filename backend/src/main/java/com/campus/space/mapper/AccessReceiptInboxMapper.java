package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.AccessReceiptInbox;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 回执受理收件箱数据访问。 */
@Mapper
public interface AccessReceiptInboxMapper extends BaseMapper<AccessReceiptInbox> {

    @Select("SELECT * FROM access_receipt_inbox WHERE access_request_id = #{requestId} FOR UPDATE")
    AccessReceiptInbox selectByRequestForUpdate(@Param("requestId") Long requestId);

    @Select("SELECT * FROM access_receipt_inbox WHERE id = #{id}")
    AccessReceiptInbox selectByInboxId(@Param("id") Long id);

    @Select("SELECT id FROM access_receipt_inbox WHERE processing_status = 'RECEIVED' "
            + "AND id > #{afterId} ORDER BY id LIMIT 100")
    List<Long> selectPendingIds(@Param("afterId") long afterId);

    @Select("SELECT COUNT(1) FROM access_receipt_inbox i JOIN access_request r "
            + "ON r.id = i.access_request_id WHERE r.reservation_id = #{reservationId} "
            + "AND i.processing_status = 'RECEIVED'")
    long countReceivedForReservation(@Param("reservationId") Long reservationId);
}
