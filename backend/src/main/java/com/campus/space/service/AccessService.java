package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.UnlockRecordQueryDto;
import com.campus.space.dto.UnlockResultDto;
import com.campus.space.dto.UnlockVerificationDto;
import com.campus.space.vo.UnlockRecordVo;
import com.campus.space.vo.UnlockResultVo;
import com.campus.space.vo.UnlockVerificationVo;

/** 门禁验证、开锁回执与使用记录查询。 */
public interface AccessService {

    UnlockVerificationVo verify(String deviceCode, String credential, UnlockVerificationDto dto);

    UnlockResultVo receipt(String deviceCode, String credential, UnlockResultDto dto);

    PageData<UnlockRecordVo> records(UnlockRecordQueryDto query);
}
