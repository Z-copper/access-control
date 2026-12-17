package com.campus.space.service.impl;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.mapper.AccessReceiptInboxMapper;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.pojo.AccessReceiptInbox;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.service.ServiceEpochService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 回执受理：在独立事务中先落库可信受理时刻，避免与未到场任务竞争时丢失及时回执。 */
@Service
public class ReceiptAdmissionService {

    private final AccessReceiptInboxMapper inboxMapper;
    private final AccessRequestMapper requestMapper;
    private final ServiceEpochService epochService;

    public ReceiptAdmissionService(AccessReceiptInboxMapper inboxMapper, AccessRequestMapper requestMapper,
                                   ServiceEpochService epochService) {
        this.inboxMapper = inboxMapper;
        this.requestMapper = requestMapper;
        this.epochService = epochService;
    }

    @Transactional
    public Long admit(AccessRequest request, String result) {
        // 同一请求先串行化，再查收件箱，避免并发对不存在的收件箱行加间隙锁导致死锁。
        if (requestMapper.selectByIdForUpdate(request.getId()) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "验证请求不存在");
        }
        AccessReceiptInbox existing = inboxMapper.selectByRequestForUpdate(request.getId());
        if (existing != null) {
            if (!existing.getResult().equals(result)) {
                throw new BusinessException(ErrorCode.CONFLICT, "同一验证请求的回执结果不一致");
            }
            return existing.getId();
        }
        AccessReceiptInbox inbox = new AccessReceiptInbox();
        inbox.setAccessRequestId(request.getId());
        inbox.setEpochId(epochService.currentEpochId());
        inbox.setAdmittedAt(LocalDateTime.now());
        inbox.setResult(result);
        inbox.setProcessingStatus("RECEIVED");
        try {
            inboxMapper.insert(inbox);
            return inbox.getId();
        } catch (DuplicateKeyException ex) {
            AccessReceiptInbox clash = inboxMapper.selectByRequestForUpdate(request.getId());
            if (clash == null) {
                throw ex;
            }
            if (!clash.getResult().equals(result)) {
                throw new BusinessException(ErrorCode.CONFLICT, "同一验证请求的回执结果不一致");
            }
            return clash.getId();
        }
    }
}
