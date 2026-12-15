package com.campus.space.service;

import com.campus.space.common.PageData;
import com.campus.space.dto.AdminCancelDto;
import com.campus.space.dto.PasswordResetDto;
import com.campus.space.dto.ReservationCancelDto;
import com.campus.space.dto.ReservationCreateDto;
import com.campus.space.dto.ReservationQueryDto;
import com.campus.space.vo.CancelResultVo;
import com.campus.space.vo.FinishResultVo;
import com.campus.space.vo.PasswordResetResultVo;
import com.campus.space.vo.PasswordVo;
import com.campus.space.vo.ReservationVo;

/** 自习间预约：创建、本人查询、取消、查看密码、提前结束；管理员取消与密码重置。 */
public interface ReservationService {

    ReservationVo create(ReservationCreateDto dto, String idempotencyKey);

    PageData<ReservationVo> list(ReservationQueryDto query);

    ReservationVo detail(Long reservationId);

    CancelResultVo cancel(Long reservationId, ReservationCancelDto dto, String idempotencyKey);

    PasswordVo password(Long reservationId);

    CancelResultVo adminCancel(Long reservationId, AdminCancelDto dto, String idempotencyKey);

    PasswordResetResultVo resetPassword(Long reservationId, PasswordResetDto dto, String idempotencyKey);

    FinishResultVo finish(Long reservationId);
}
