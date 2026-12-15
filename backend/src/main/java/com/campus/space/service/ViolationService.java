package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.dto.ViolationRevokeDto;
import com.campus.space.vo.ViolationRevokeVo;
import com.campus.space.vo.ViolationVo;

/** 违约记录：本人查询与管理员撤销（保留原记录）。 */
public interface ViolationService {

    PageData<ViolationVo> list(PageQueryDto query);

    ViolationRevokeVo revoke(Long violationId, ViolationRevokeDto dto, String idempotencyKey);
}
