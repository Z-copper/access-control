package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.UnlockResultDto;
import com.campus.space.dto.UnlockVerificationDto;
import com.campus.space.service.AccessService;
import com.campus.space.vo.UnlockResultVo;
import com.campus.space.vo.UnlockVerificationVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 假设门锁协议接口：请求头携带 X-Device-Code 与 X-Device-Credential 进行设备认证；
 * 不返回任何密码或凭证明文，日志与 URL 不保存凭证。
 */
@RestController
@RequestMapping("/api/device")
@Tag(name = "门锁协议", description = "设备密码验证与开锁结果回执（假设门锁，非真实硬件）")
public class DeviceController {

    private final AccessService accessService;

    public DeviceController(AccessService accessService) {
        this.accessService = accessService;
    }

    @PostMapping("/unlock-verifications")
    @Operation(summary = "密码验证", description = "允许开锁不等于已签到；成功回执后才完成首次签到。设备凭证从请求头读取")
    public Result<UnlockVerificationVo> verify(
            @RequestHeader(value = "X-Device-Code", required = false) String deviceCode,
            @RequestHeader(value = "X-Device-Credential", required = false) String credential,
            @Valid @RequestBody UnlockVerificationDto dto) {
        return Result.ok(accessService.verify(deviceCode, credential, dto));
    }

    @PostMapping("/unlock-results")
    @Operation(summary = "开锁结果回执", description = "按服务端可信受理时刻判断有效性；重复相同结果幂等，矛盾结果返回 409")
    public Result<UnlockResultVo> result(
            @RequestHeader(value = "X-Device-Code", required = false) String deviceCode,
            @RequestHeader(value = "X-Device-Credential", required = false) String credential,
            @Valid @RequestBody UnlockResultDto dto) {
        return Result.ok(accessService.receipt(deviceCode, credential, dto));
    }
}
