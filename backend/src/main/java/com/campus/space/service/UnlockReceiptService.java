package com.campus.space.service;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.dto.UnlockResultDto;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.DoorLock;
import com.campus.space.vo.UnlockResultVo;
import com.campus.space.service.impl.ReceiptAdmissionService;
import com.campus.space.service.impl.ReceiptProcessorService;
import org.springframework.stereotype.Service;

/**
 * 回执处理编排：先认证设备并核对验证请求，再在独立短事务中落库“受理时刻”（access_receipt_inbox），
 * 最后在业务事务中按受理时刻处理并更新请求/预约/事件。失败或延迟的回执不会恢复已失效的预约。
 */
@Service
public class UnlockReceiptService {

    private final DeviceCredentialService deviceCredentialService;
    private final AccessRequestMapper accessRequestMapper;
    private final ReceiptAdmissionService admissionService;
    private final ReceiptProcessorService processorService;

    public UnlockReceiptService(DeviceCredentialService deviceCredentialService,
                                AccessRequestMapper accessRequestMapper,
                                ReceiptAdmissionService admissionService,
                                ReceiptProcessorService processorService) {
        this.deviceCredentialService = deviceCredentialService;
        this.accessRequestMapper = accessRequestMapper;
        this.admissionService = admissionService;
        this.processorService = processorService;
    }

    public UnlockResultVo receipt(String deviceCode, String credential, UnlockResultDto dto) {
        DoorLock device = deviceCredentialService.authenticate(deviceCode, credential);
        String requestId = dto.getRequestId().trim();
        AccessRequest request = accessRequestMapper.selectByDeviceRequest(device.getId(), requestId);
        if (request == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "验证请求不存在");
        }
        Long inboxId = admissionService.admit(request, dto.getResult());
        String processingStatus = processorService.process(inboxId);
        return new UnlockResultVo(requestId, processingStatus);
    }
}
