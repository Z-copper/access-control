package com.campus.space.service;

import com.campus.space.dto.AiChatDto;
import com.campus.space.dto.AiReservationDraftConfirmDto;
import com.campus.space.dto.AiReservationDraftCreateDto;
import com.campus.space.vo.AiAnswerVo;
import com.campus.space.vo.AiConfirmVo;
import com.campus.space.vo.AiDraftVo;

/** AI 助手：只读咨询（规则/本人预约/本人违约）、预约草稿与确认。 */
public interface AiService {

    AiAnswerVo chat(AiChatDto dto);

    AiDraftVo createDraft(AiReservationDraftCreateDto dto, String idempotencyKey);

    AiConfirmVo confirmDraft(Long draftId, AiReservationDraftConfirmDto dto, String idempotencyKey);
}
