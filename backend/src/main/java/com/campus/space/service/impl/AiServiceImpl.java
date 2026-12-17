package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import com.campus.space.dto.AiChatDto;
import com.campus.space.dto.AiReservationDraftConfirmDto;
import com.campus.space.dto.AiReservationDraftCreateDto;
import com.campus.space.dto.GroupApplicationCreateDto;
import com.campus.space.dto.ReservationCreateDto;
import com.campus.space.mapper.AiReservationDraftMapper;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.GroupApplicationMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.RoomExceptionMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.RoomOpenRuleMapper;
import com.campus.space.mapper.RoomTypeMapper;
import com.campus.space.mapper.ViolationRecordMapper;
import com.campus.space.pojo.AiReservationDraft;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.GroupApplication;
import com.campus.space.pojo.Reservation;
import com.campus.space.pojo.Room;
import com.campus.space.pojo.RoomException;
import com.campus.space.pojo.RoomOpenRule;
import com.campus.space.pojo.RoomType;
import com.campus.space.pojo.ViolationRecord;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AiService;
import com.campus.space.service.DeepSeekClient;
import com.campus.space.service.GroupApplicationService;
import com.campus.space.service.IdempotencyService;
import com.campus.space.service.ReservationService;
import com.campus.space.vo.AiAnswerVo;
import com.campus.space.vo.AiConfirmVo;
import com.campus.space.vo.AiDraftVo;
import com.campus.space.vo.GroupApplicationVo;
import com.campus.space.vo.ReservationVo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * AI 助手实现：
 * - chat 只读：按意图（参数指定或模型分类，失败时关键词兜底）查询当前登录学生的授权数据或公开规则，
 *   再由模型基于查询结果组织回答；模型不可用/超时/返回为空时降级为系统查询结果并标记 degraded。
 * - 草稿：模型只解析房间类型与起止时间；字段不齐返回 NEEDS_INFO 不建草稿；齐备并通过校验后建 10 分钟有效 PENDING 草稿（不占房），
 *   request_data 只保存结构化参数，不保存完整对话/密钥/密码；候选房间列表只含房间与容量信息。
 * - 确认：仅本人、未过期、PENDING 可确认；按房间类型复用原提交预约或团体申请服务（相同业务校验），重复确认返回同一结果。
 */
@Service
public class AiServiceImpl implements AiService {

    private static final Logger log = LoggerFactory.getLogger(AiServiceImpl.class);
    private static final Pattern KEY_PATTERN = Pattern.compile("\\A[\\x21-\\x7E]{16,64}\\z");
    private static final String SYSTEM_CLASSIFY = "你是意图分类器。根据用户问题只返回 JSON：{\"intent\":\"RULES\"|\"MY_RESERVATIONS\"|\"MY_VIOLATIONS\"}。"
            + "规则、开放时间、休息时间、预约次数与时长 -> RULES；查询本人预约记录 -> MY_RESERVATIONS；查询本人违约记录 -> MY_VIOLATIONS。不要输出其他内容。";
    private static final String SYSTEM_ANSWER = "你是校园空间预约系统的只读咨询助手。只能依据给定的系统查询数据回答；不得编造；"
            + "不得查询或透露他人数据；不得给出开门密码、设备凭证、密钥或令牌；分页数据为空只能说明当前页无记录；"
            + "分页数据仅代表当前页，不得据此断言总数或其他页面没有记录；预约PENDING表示待使用、IN_USE表示使用中；"
            + "问题涉及他人数据时说明无权查询。回答简洁中文。";
    private static final String SYSTEM_PARSE = "你是校园空间预约的结构化解析器。根据用户描述提取 roomType（STUDY 或 ACTIVITY）、"
            + "startAt、endAt（ISO 8601 带 +08:00，例如 2026-12-16T10:00:00+08:00）。无法确定的字段输出 null。"
            + "只返回 JSON：{\"roomType\":...,\"startAt\":...,\"endAt\":...}。";

    private final DeepSeekClient deepSeekClient;
    private final ObjectMapper objectMapper;
    private final ReservationMapper reservationMapper;
    private final ViolationRecordMapper violationMapper;
    private final GroupApplicationMapper groupApplicationMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final DoorLockMapper doorLockMapper;
    private final RoomOpenRuleMapper openRuleMapper;
    private final RoomExceptionMapper exceptionMapper;
    private final AiReservationDraftMapper draftMapper;
    private final ReservationService reservationService;
    private final GroupApplicationService groupApplicationService;
    private final IdempotencyService idempotencyService;
    private final CampusProperties properties;

    public AiServiceImpl(DeepSeekClient deepSeekClient, ObjectMapper objectMapper,
                         ReservationMapper reservationMapper, ViolationRecordMapper violationMapper,
                         GroupApplicationMapper groupApplicationMapper, RoomTypeMapper roomTypeMapper,
                         CampusOperatingPolicyMapper policyMapper, RoomMapper roomMapper,
                         BuildingMapper buildingMapper, DoorLockMapper doorLockMapper,
                         RoomOpenRuleMapper openRuleMapper, RoomExceptionMapper exceptionMapper,
                         AiReservationDraftMapper draftMapper, ReservationService reservationService,
                         GroupApplicationService groupApplicationService,
                         IdempotencyService idempotencyService, CampusProperties properties) {
        this.deepSeekClient = deepSeekClient;
        this.objectMapper = objectMapper;
        this.reservationMapper = reservationMapper;
        this.violationMapper = violationMapper;
        this.groupApplicationMapper = groupApplicationMapper;
        this.roomTypeMapper = roomTypeMapper;
        this.policyMapper = policyMapper;
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.doorLockMapper = doorLockMapper;
        this.openRuleMapper = openRuleMapper;
        this.exceptionMapper = exceptionMapper;
        this.draftMapper = draftMapper;
        this.reservationService = reservationService;
        this.groupApplicationService = groupApplicationService;
        this.idempotencyService = idempotencyService;
        this.properties = properties;
    }

    // ------------------------------------------------------------ 只读咨询

    @Override
    public AiAnswerVo chat(AiChatDto dto) {
        LoginUser current = CurrentUser.get();
        String intent = dto.getIntent() != null ? dto.getIntent() : classifyIntent(dto.getMessage());
        if (!"RULES".equals(intent) && !"MY_RESERVATIONS".equals(intent) && !"MY_VIOLATIONS".equals(intent)) {
            intent = "RULES";
        }
        int page = dto.getPage() == null || dto.getPage() < 1 ? 1 : dto.getPage();
        int pageSize = dto.getPageSize() == null ? 10 : Math.min(Math.max(dto.getPageSize(), 1), 50);
        List<Map<String, Object>> items;
        switch (intent) {
            case "MY_RESERVATIONS" -> items = reservationItems(current.getUserId(), page, pageSize);
            case "MY_VIOLATIONS" -> items = violationItems(current.getUserId(), page, pageSize);
            default -> items = ruleItems();
        }
        LocalDateTime queriedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        String contextJson;
        try {
            contextJson = objectMapper.writeValueAsString(items);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "咨询数据处理失败，请稍后重试");
        }
        String pageContext = "RULES".equals(intent) ? "" : "\n查询范围：仅第 " + page + " 页，每页最多 " + pageSize
                + " 条；不得将本页数量当作全部数量或断言其他日期没有记录。";
        String answer;
        boolean degraded = false;
        try {
            answer = deepSeekClient.complete(SYSTEM_ANSWER, "用户问题：" + dto.getMessage()
                    + "\n系统查询数据（仅当前登录学生的授权只读数据，JSON）：\n" + contextJson
                    + pageContext + "\n请依据以上数据回答；分页数据为空时只说明当前页没有记录。");
            if (answer == null || answer.isBlank()) {
                throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 返回为空");
            }
        } catch (BusinessException ex) {
            degraded = true;
            answer = fallbackAnswer(intent, items);
            log.warn("AI 回答降级: intent={}, reason={}", intent, ex.getMessage());
        }
        AiAnswerVo vo = new AiAnswerVo();
        vo.setAnswer(answer.trim());
        vo.setSource(intent);
        vo.setQueriedAt(queriedAt);
        vo.setItems(items);
        vo.setDegraded(degraded);
        return vo;
    }

    private String classifyIntent(String message) {
        String raw = null;
        try {
            raw = deepSeekClient.complete(SYSTEM_CLASSIFY, "用户问题：" + message);
        } catch (BusinessException ignored) {
            // 分类失败时使用本地关键词兜底，由后续回答步骤决定是否降级
        }
        if (raw != null) {
            JsonNode node = readJsonObject(raw);
            if (node != null) {
                String value = node.path("intent").asText("");
                if ("RULES".equals(value) || "MY_RESERVATIONS".equals(value) || "MY_VIOLATIONS".equals(value)) {
                    return value;
                }
            }
        }
        String text = message == null ? "" : message;
        if (text.contains("违约") || text.contains("未到场")) {
            return "MY_VIOLATIONS";
        }
        if (text.contains("我的预约") || text.contains("预约记录") || text.contains("我的预约情况")) {
            return "MY_RESERVATIONS";
        }
        return "RULES";
    }

    private List<Map<String, Object>> reservationItems(Long userId, int page, int pageSize) {
        Page<Reservation> result = reservationMapper.selectPage(new Page<>(page, pageSize),
                new QueryWrapper<Reservation>().eq("user_id", userId)
                        .orderByDesc("start_at").orderByDesc("id"));
        List<Reservation> rows = result.getRecords();
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> roomIds = rows.stream().map(Reservation::getRoomId).collect(Collectors.toSet());
        Map<Long, String> roomNames = new HashMap<>();
        roomMapper.selectBatchIds(roomIds).forEach(room -> roomNames.put(room.getId(), room.getRoomName()));
        List<Map<String, Object>> items = new ArrayList<>();
        for (Reservation reservation : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(reservation.getId()));
            item.put("roomId", String.valueOf(reservation.getRoomId()));
            item.put("roomName", roomNames.get(reservation.getRoomId()));
            item.put("startAt", reservation.getStartAt());
            item.put("plannedEndAt", reservation.getPlannedEndAt());
            item.put("actualEndAt", reservation.getActualEndAt());
            item.put("status", reservation.getStatus());
            items.add(item);
        }
        return items;
    }

    private List<Map<String, Object>> violationItems(Long userId, int page, int pageSize) {
        Page<ViolationRecord> result = violationMapper.selectPage(new Page<>(page, pageSize),
                new QueryWrapper<ViolationRecord>().eq("user_id", userId)
                        .orderByDesc("occurred_at").orderByDesc("id"));
        List<Map<String, Object>> items = new ArrayList<>();
        for (ViolationRecord record : result.getRecords()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(record.getId()));
            item.put("reservationId", String.valueOf(record.getReservationId()));
            item.put("type", record.getViolationType());
            item.put("status", record.getStatus());
            item.put("occurredAt", record.getOccurredAt());
            item.put("handledAt", record.getHandledAt());
            item.put("handlingReason", record.getHandlingReason());
            items.add(item);
        }
        return items;
    }

    private List<Map<String, Object>> ruleItems() {
        List<Map<String, Object>> items = new ArrayList<>();
        List<RoomType> types = roomTypeMapper.selectList(new QueryWrapper<RoomType>().orderByAsc("id"));
        for (RoomType type : types) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("typeCode", type.getTypeCode());
            item.put("typeName", type.getTypeName());
            item.put("requiresApproval", type.getRequiresApproval());
            item.put("maxDurationMinutes", type.getMaxDurationMinutes());
            item.put("slotMinutes", type.getSlotMinutes());
            item.put("maxAdvanceDays", type.getMaxAdvanceDays());
            item.put("dailyLimit", type.getDailyLimit());
            item.put("cancelBeforeMinutes", type.getCancelBeforeMinutes());
            item.put("earlyOpenMinutes", type.getPasswordEarlyMinutes());
            item.put("checkinDeadlineMinutes", type.getCheckinDeadlineMinutes());
            item.put("receiptTtlSeconds", type.getReceiptTtlSeconds());
            items.add(item);
        }
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy != null) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("topic", "REST_WINDOW");
            item.put("restStart", String.valueOf(policy.getRestStart()));
            item.put("restEnd", String.valueOf(policy.getRestEnd()));
            items.add(item);
        }
        return items;
    }

    private String fallbackAnswer(String intent, List<Map<String, Object>> items) {
        String head = "AI 服务暂不可用，以下为系统只读查询结果（降级显示）：";
        if ("MY_RESERVATIONS".equals(intent)) {
            if (items.isEmpty()) {
                return head + "查询成功，当前页没有本人预约记录。";
            }
            return head + "本页返回 " + items.size() + " 条本人预约，明细见 items（仅本人数据）。";
        }
        if ("MY_VIOLATIONS".equals(intent)) {
            if (items.isEmpty()) {
                return head + "查询成功，当前页没有本人违约记录。";
            }
            return head + "本页返回 " + items.size() + " 条本人违约记录，明细见 items（仅本人数据）。";
        }
        return head + "已返回当前自习间、活动室的预约规则与校园休息时间，明细见 items。";
    }

    // ------------------------------------------------------------ 预约草稿

    @Override
    @Transactional
    public AiDraftVo createDraft(AiReservationDraftCreateDto dto, String idempotencyKey) {
        requireKey(idempotencyKey);
        LoginUser current = CurrentUser.get();
        String roomType = dto.getRoomType();
        LocalDateTime start = dto.getDesiredStartAt();
        LocalDateTime end = dto.getDesiredEndAt();
        if (roomType == null || start == null || end == null) {
            String raw = null;
            try {
                StringBuilder user = new StringBuilder("用户描述：").append(dto.getMessage());
                if (roomType != null) {
                    user.append("\n已知房间类型：").append(roomType);
                }
                if (start != null) {
                    user.append("\n已知开始时间：").append(start.toString());
                }
                if (end != null) {
                    user.append("\n已知结束时间：").append(end.toString());
                }
                raw = deepSeekClient.complete(SYSTEM_PARSE, user.toString());
            } catch (BusinessException ex) {
                if (roomType == null || start == null || end == null) {
                    throw ex;
                }
            }
            if (raw != null) {
                JsonNode node = readJsonObject(raw);
                if (node != null) {
                    if (roomType == null) {
                        String parsedType = node.path("roomType").asText("");
                        if ("STUDY".equals(parsedType) || "ACTIVITY".equals(parsedType)) {
                            roomType = parsedType;
                        }
                    }
                    if (start == null) {
                        start = parseDateTime(node, "startAt");
                    }
                    if (end == null) {
                        end = parseDateTime(node, "endAt");
                    }
                }
            }
        }
        List<String> missing = new ArrayList<>();
        if (roomType == null || !("STUDY".equals(roomType) || "ACTIVITY".equals(roomType))) {
            missing.add("roomType");
        }
        if (start == null) {
            missing.add("desiredStartAt");
        }
        if (end == null) {
            missing.add("desiredEndAt");
        }
        if (!missing.isEmpty()) {
            AiDraftVo vo = new AiDraftVo();
            vo.setStatus("NEEDS_INFO");
            vo.setMissingFields(missing);
            vo.setRoomType(roomType);
            vo.setDesiredStartAt(start);
            vo.setDesiredEndAt(end);
            return vo;
        }
        ApiIdempotency existing = idempotencyService.begin("ai.draft.create", idempotencyKey, dto);
        if (existing != null) {
            return replayDraft(existing, current);
        }
        RoomType type = roomTypeMapper.selectOne(new QueryWrapper<RoomType>().eq("type_code", roomType));
        if (type == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "房间类型不存在");
        }
        validateDraftTimes(type, start, end);
        List<AiDraftVo.CandidateVo> candidates = computeCandidates(type, start, end);
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        AiReservationDraft draft = new AiReservationDraft();
        draft.setUserId(current.getUserId());
        draft.setRoomTypeId(type.getId());
        draft.setDesiredStartAt(start);
        draft.setDesiredEndAt(end);
        draft.setCandidatesJson(toJson(candidates));
        Map<String, Object> requestData = new LinkedHashMap<>();
        requestData.put("roomType", type.getTypeCode());
        requestData.put("desiredStartAt", start.toString());
        requestData.put("desiredEndAt", end.toString());
        draft.setRequestDataJson(toJson(requestData));
        draft.setStatus("PENDING");
        draft.setExpiresAt(now.plusMinutes(10));
        draftMapper.insert(draft);
        idempotencyService.complete(current, "ai.draft.create", idempotencyKey, "AI_DRAFT",
                String.valueOf(draft.getId()));
        log.info("AI 预约草稿已创建: draftId={}, userId={}, roomType={}", draft.getId(),
                current.getUserId(), roomType);
        return buildDraftVo(draft, type.getTypeCode(), candidates);
    }

    private void requireKey(String idempotencyKey) {
        if (idempotencyKey == null || !KEY_PATTERN.matcher(idempotencyKey).matches()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "缺少或非法的 Idempotency-Key：需 16—64 个 ASCII 可见字符");
        }
    }

    private void validateDraftTimes(RoomType type, LocalDateTime start, LocalDateTime end) {
        LocalDateTime now = LocalDateTime.now();
        if (!end.isAfter(start)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "结束时间必须晚于开始时间");
        }
        if (start.isBefore(now)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "开始时间不得早于当前时间");
        }
        int slot = type.getSlotMinutes() == null ? 30 : type.getSlotMinutes();
        int maxDuration = type.getMaxDurationMinutes() == null ? 240 : type.getMaxDurationMinutes();
        int maxAdvance = type.getMaxAdvanceDays() == null ? 1 : type.getMaxAdvanceDays();
        if (!aligned(start, slot) || !aligned(end, slot)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "起止时间须按 " + slot + " 分钟粒度对齐");
        }
        if (Duration.between(start, end).toMinutes() > maxDuration) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "单次预约时长不能超过 " + maxDuration + " 分钟");
        }
        LocalDate today = LocalDate.now();
        LocalDate date = start.toLocalDate();
        if (date.isBefore(today) || date.isAfter(today.plusDays(maxAdvance))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "STUDY".equals(type.getTypeCode())
                            ? "自习间只能预约今天和明天"
                            : "活动室只能预约今天及之后 " + maxAdvance + " 天内的时段");
        }
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法校验草稿");
        }
        if (intersectsRestWindow(start, end, policy)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "预约时段不得与校园休息时间（" + policy.getRestStart() + "—次日" + policy.getRestEnd() + "）重叠");
        }
    }

    private List<AiDraftVo.CandidateVo> computeCandidates(RoomType type, LocalDateTime start, LocalDateTime end) {
        List<Room> rooms = roomMapper.selectList(new QueryWrapper<Room>()
                .eq("room_type_id", type.getId()).eq("status", "OPEN").orderByAsc("id"));
        if (rooms.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> roomIds = rooms.stream().map(Room::getId).toList();
        Set<Long> buildingIds = rooms.stream().map(Room::getBuildingId).collect(Collectors.toSet());
        Map<Long, Building> buildings = new HashMap<>();
        if (!buildingIds.isEmpty()) {
            buildingMapper.selectBatchIds(buildingIds).forEach(b -> buildings.put(b.getId(), b));
        }
        Map<Long, DoorLock> locks = new HashMap<>();
        for (DoorLock lock : doorLockMapper.selectList(new QueryWrapper<DoorLock>().in("room_id", roomIds))) {
            locks.put(lock.getRoomId(), lock);
        }
        int weekday = start.getDayOfWeek().getValue();
        List<AiDraftVo.CandidateVo> candidates = new ArrayList<>();
        for (Room room : rooms) {
            Building building = buildings.get(room.getBuildingId());
            if (building == null || !"ENABLED".equals(building.getStatus())) {
                continue;
            }
            DoorLock lock = locks.get(room.getId());
            if (lock == null || !"NORMAL".equals(lock.getStatus())) {
                continue;
            }
            List<RoomOpenRule> rules = openRuleMapper.selectList(new QueryWrapper<RoomOpenRule>()
                    .eq("room_id", room.getId()).eq("weekday", weekday).eq("status", "ENABLED"));
            List<RoomException> exceptions = exceptionMapper.selectList(new QueryWrapper<RoomException>()
                    .eq("room_id", room.getId()).eq("status", "ACTIVE")
                    .lt("start_at", end).gt("end_at", start));
            boolean closed = exceptions.stream().anyMatch(item -> "CLOSED".equals(item.getExceptionType())
                    && item.getStartAt().isBefore(end) && item.getEndAt().isAfter(start));
            if (closed) {
                continue;
            }
            boolean ruleCovers = rules.stream().anyMatch(rule ->
                    !rule.getStartTime().isAfter(start.toLocalTime()) && !rule.getEndTime().isBefore(end.toLocalTime()));
            boolean openCovers = exceptions.stream().anyMatch(item -> "OPEN".equals(item.getExceptionType())
                    && !item.getStartAt().isAfter(start) && !item.getEndAt().isBefore(end));
            if (!ruleCovers && !openCovers) {
                continue;
            }
            if (reservationMapper.countRoomConflicts(room.getId(), start, end) > 0) {
                continue;
            }
            candidates.add(new AiDraftVo.CandidateVo(String.valueOf(room.getId()), room.getRoomName(),
                    room.getRoomCode(), building.getBuildingName(), room.getCapacity()));
        }
        return candidates;
    }

    private AiDraftVo replayDraft(ApiIdempotency existing, LoginUser current) {
        if (!"AI_DRAFT".equals(existing.getResultType()) || existing.getResultId() == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录缺少草稿结果");
        }
        AiReservationDraft draft = draftMapper.selectById(Long.valueOf(existing.getResultId()));
        if (draft == null || !draft.getUserId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的草稿不存在");
        }
        RoomType type = roomTypeMapper.selectById(draft.getRoomTypeId());
        return buildDraftVo(draft, type == null ? draft.getRequestDataJson() : type.getTypeCode(),
                parseCandidates(draft.getCandidatesJson()));
    }

    private AiDraftVo buildDraftVo(AiReservationDraft draft, String roomTypeCode,
                                   List<AiDraftVo.CandidateVo> candidates) {
        AiDraftVo vo = new AiDraftVo();
        vo.setStatus(draft.getStatus());
        vo.setMissingFields(new ArrayList<>());
        vo.setDraftId(String.valueOf(draft.getId()));
        vo.setExpiresAt(draft.getExpiresAt());
        vo.setCandidates(candidates);
        vo.setRoomType(roomTypeCode);
        vo.setDesiredStartAt(draft.getDesiredStartAt());
        vo.setDesiredEndAt(draft.getDesiredEndAt());
        return vo;
    }

    private List<AiDraftVo.CandidateVo> parseCandidates(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<AiDraftVo.CandidateVo>>() { });
        } catch (Exception ex) {
            return new ArrayList<>();
        }
    }

    // ------------------------------------------------------------ 确认草稿

    @Override
    @Transactional
    public AiConfirmVo confirmDraft(Long draftId, AiReservationDraftConfirmDto dto, String idempotencyKey) {
        requireKey(idempotencyKey);
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", draftId);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("ai.draft.confirm", idempotencyKey, payload);
        if (existing != null) {
            if (!"AI_DRAFT".equals(existing.getResultType()) || existing.getResultId() == null) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等记录缺少草稿结果");
            }
            AiReservationDraft draft = draftMapper.selectById(Long.valueOf(existing.getResultId()));
            if (draft == null || !draft.getUserId().equals(current.getUserId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的草稿不存在");
            }
            return buildConfirmedResult(draft);
        }
        AiReservationDraft draft = draftMapper.selectByIdForUpdate(draftId);
        if (draft == null || !draft.getUserId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约草稿不存在");
        }
        if ("CONFIRMED".equals(draft.getStatus())) {
            AiConfirmVo result = buildConfirmedResult(draft);
            idempotencyService.complete(current, "ai.draft.confirm", idempotencyKey, "AI_DRAFT",
                    String.valueOf(draftId));
            return result;
        }
        if (!"PENDING".equals(draft.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约草稿已失效，请重新生成");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        if (!now.isBefore(draft.getExpiresAt())) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约草稿已过期，请重新生成");
        }
        Room room = roomMapper.selectById(dto.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        if (!room.getRoomTypeId().equals(draft.getRoomTypeId())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "房间类型与草稿不一致，请重新生成草稿");
        }
        RoomType type = roomTypeMapper.selectById(room.getRoomTypeId());
        if (type == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "房间类型配置缺失");
        }
        String aiKey = "ai-draft-" + String.format("%016d", draftId);
        String resultType;
        String resultStatus;
        if ("STUDY".equals(type.getTypeCode())) {
            ReservationCreateDto request = new ReservationCreateDto();
            request.setRoomId(room.getId());
            request.setStartAt(dto.getStartAt());
            request.setEndAt(dto.getEndAt());
            ReservationVo created = reservationService.create(request, aiKey);
            resultType = "RESERVATION";
            resultStatus = created.getStatus();
            draftMapper.update(null, new UpdateWrapper<AiReservationDraft>()
                    .eq("id", draftId).eq("status", "PENDING")
                    .set("status", "CONFIRMED")
                    .set("selected_room_id", room.getId())
                    .set("confirmed_reservation_id", Long.valueOf(created.getId())));
        } else if ("ACTIVITY".equals(type.getTypeCode())) {
            if (isBlank(dto.getGroupName()) || isBlank(dto.getEventName()) || dto.getExpectedPeople() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "活动室申请需提供 groupName、eventName、expectedPeople");
            }
            GroupApplicationCreateDto request = new GroupApplicationCreateDto();
            request.setRoomId(room.getId());
            request.setGroupName(dto.getGroupName().trim());
            request.setEventName(dto.getEventName().trim());
            request.setExpectedPeople(dto.getExpectedPeople());
            request.setStartAt(dto.getStartAt());
            request.setEndAt(dto.getEndAt());
            GroupApplicationVo created = groupApplicationService.create(request, aiKey);
            resultType = "GROUP_APPLICATION";
            resultStatus = created.getStatus();
            draftMapper.update(null, new UpdateWrapper<AiReservationDraft>()
                    .eq("id", draftId).eq("status", "PENDING")
                    .set("status", "CONFIRMED")
                    .set("selected_room_id", room.getId())
                    .set("confirmed_group_application_id", Long.valueOf(created.getId())));
        } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "房间类型不支持 AI 预约");
        }
        idempotencyService.complete(current, "ai.draft.confirm", idempotencyKey, "AI_DRAFT",
                String.valueOf(draftId));
        return new AiConfirmVo(resultType, draftResultId(draft, resultType), resultStatus);
    }

    private String draftResultId(AiReservationDraft draft, String resultType) {
        AiReservationDraft latest = draftMapper.selectById(draft.getId());
        if (latest == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约草稿不存在");
        }
        if ("RESERVATION".equals(resultType)) {
            return String.valueOf(latest.getConfirmedReservationId());
        }
        return String.valueOf(latest.getConfirmedGroupApplicationId());
    }

    private AiConfirmVo buildConfirmedResult(AiReservationDraft draft) {
        if (draft.getConfirmedReservationId() != null) {
            Reservation reservation = reservationMapper.selectById(draft.getConfirmedReservationId());
            return new AiConfirmVo("RESERVATION", String.valueOf(draft.getConfirmedReservationId()),
                    reservation == null ? "UNKNOWN" : reservation.getStatus());
        }
        if (draft.getConfirmedGroupApplicationId() != null) {
            GroupApplication application = groupApplicationMapper.selectById(draft.getConfirmedGroupApplicationId());
            return new AiConfirmVo("GROUP_APPLICATION", String.valueOf(draft.getConfirmedGroupApplicationId()),
                    application == null ? "UNKNOWN" : application.getStatus());
        }
        throw new BusinessException(ErrorCode.CONFLICT, "预约草稿尚未确认");
    }

    // ------------------------------------------------------------ 工具

    private JsonNode readJsonObject(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            int firstLine = text.indexOf('\n');
            if (firstLine > 0) {
                text = text.substring(firstLine + 1);
            }
            int endFence = text.lastIndexOf("```");
            if (endFence >= 0) {
                text = text.substring(0, endFence);
            }
            text = text.trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(text.substring(start, end + 1));
            return node != null && node.isObject() ? node : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private LocalDateTime parseDateTime(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            return objectMapper.treeToValue(value, LocalDateTime.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("AI 草稿序列化失败", ex);
        }
    }

    private boolean aligned(LocalDateTime time, int slotMinutes) {
        return time.getSecond() == 0 && time.getNano() == 0 && time.getMinute() % slotMinutes == 0;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private boolean intersectsRestWindow(LocalDateTime start, LocalDateTime end, CampusOperatingPolicy policy) {
        LocalDate day = start.toLocalDate().minusDays(1);
        LocalDate lastDay = end.toLocalDate();
        while (!day.isAfter(lastDay)) {
            LocalDateTime restStart = day.atTime(policy.getRestStart());
            LocalDateTime restEnd = day.plusDays(1).atTime(policy.getRestEnd());
            if (start.isBefore(restEnd) && end.isAfter(restStart)) {
                return true;
            }
            day = day.plusDays(1);
        }
        return false;
    }
}
