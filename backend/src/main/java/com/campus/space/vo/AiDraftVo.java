package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** AI 预约草稿结果。 */
@Data
public class AiDraftVo {

    private String status;
    private List<String> missingFields;
    private String draftId;
    private LocalDateTime expiresAt;
    private List<CandidateVo> candidates;
    private String roomType;
    private LocalDateTime desiredStartAt;
    private LocalDateTime desiredEndAt;

    /** 候选房间（只含房间与容量信息，不含密码或凭证）。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateVo {
        private String roomId;
        private String roomName;
        private String roomCode;
        private String buildingName;
        private Integer capacity;
    }
}
