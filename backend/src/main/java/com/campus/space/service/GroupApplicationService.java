package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.GroupApplicationCreateDto;
import com.campus.space.dto.GroupApplicationQueryDto;
import com.campus.space.dto.GroupCancelDto;
import com.campus.space.dto.GroupReviewDto;
import com.campus.space.vo.GroupApplicationVo;
import com.campus.space.vo.GroupCancelVo;

/** 活动室团体申请：创建/修改（审核前）、查询、审核（通过生成预约）、撤回/取消。 */
public interface GroupApplicationService {

    GroupApplicationVo create(GroupApplicationCreateDto dto, String idempotencyKey);

    GroupApplicationVo update(Long id, GroupApplicationCreateDto dto, String idempotencyKey);

    PageData<GroupApplicationVo> list(GroupApplicationQueryDto query);

    GroupApplicationVo review(Long id, GroupReviewDto dto, String idempotencyKey);

    GroupCancelVo cancel(Long id, GroupCancelDto dto, String idempotencyKey);
}
