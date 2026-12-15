package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.mapper.NoticeMessageMapper;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.pojo.NoticeMessage;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.IdempotencyService;
import com.campus.space.service.NotificationService;
import com.campus.space.vo.NotificationReadVo;
import com.campus.space.vo.NotificationVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/** 站内通知实现：仅本人可见，重复已读保持原 readAt。 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private final NoticeMessageMapper noticeMapper;
    private final IdempotencyService idempotencyService;

    public NotificationServiceImpl(NoticeMessageMapper noticeMapper, IdempotencyService idempotencyService) {
        this.noticeMapper = noticeMapper;
        this.idempotencyService = idempotencyService;
    }

    @Override
    public PageData<NotificationVo> list(PageQueryDto query) {
        LoginUser current = CurrentUser.get();
        Page<NoticeMessage> page = noticeMapper.selectPage(new Page<>(query.getPage(), query.getPageSize()),
                new QueryWrapper<NoticeMessage>().eq("recipient_id", current.getUserId())
                        .orderByDesc("created_at").orderByDesc("id"));
        return new PageData<>(page.getTotal(), page.getRecords().stream().map(item -> {
            NotificationVo vo = new NotificationVo();
            vo.setId(item.getId());
            vo.setMessageType(item.getMessageType());
            vo.setMessageText(item.getMessageText());
            vo.setReadAt(item.getReadAt());
            vo.setCreatedAt(item.getCreatedAt());
            return vo;
        }).toList());
    }

    @Override
    @Transactional
    public NotificationReadVo markRead(Long notificationId, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", notificationId);
        ApiIdempotency existing = idempotencyService.begin("notification.read", idempotencyKey, payload);
        if (existing != null) {
            if (!"NOTIFICATION".equals(existing.getResultType())
                    || !String.valueOf(notificationId).equals(existing.getResultId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等记录与当前请求不匹配，请更换 Idempotency-Key");
            }
            NoticeMessage notice = noticeMapper.selectById(notificationId);
            if (notice == null || !notice.getRecipientId().equals(current.getUserId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的通知不存在");
            }
            return new NotificationReadVo(notice.getId(), notice.getReadAt());
        }
        NoticeMessage notice = noticeMapper.selectById(notificationId);
        if (notice == null || !notice.getRecipientId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "通知不存在");
        }
        if (notice.getReadAt() == null) {
            LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
            noticeMapper.update(null, new UpdateWrapper<NoticeMessage>()
                    .eq("id", notificationId).eq("recipient_id", current.getUserId()).isNull("read_at")
                    .set("read_at", now));
            notice.setReadAt(now);
        }
        idempotencyService.complete(current, "notification.read", idempotencyKey,
                "NOTIFICATION", String.valueOf(notificationId));
        return new NotificationReadVo(notice.getId(), notice.getReadAt());
    }
}
