package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.ReservationReviewResolveDto;
import com.campus.space.dto.ReviewQueryDto;
import com.campus.space.vo.ReviewResolveVo;
import com.campus.space.vo.ReviewVo;

/** 预约人工复核：辖区管理员查询与处理（不恢复已取消或结束的密码）。 */
public interface ReservationReviewService {

    PageData<ReviewVo> list(ReviewQueryDto query);

    ReviewResolveVo resolve(Long reviewId, ReservationReviewResolveDto dto, String idempotencyKey);
}
