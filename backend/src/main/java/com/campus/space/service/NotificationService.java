package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.vo.NotificationReadVo;
import com.campus.space.vo.NotificationVo;

/** 本人站内通知：分页查询与标记已读（正文不含密码）。 */
public interface NotificationService {

    PageData<NotificationVo> list(PageQueryDto query);

    NotificationReadVo markRead(Long notificationId, String idempotencyKey);
}
