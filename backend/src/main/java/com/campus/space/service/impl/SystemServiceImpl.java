package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.config.CampusProperties;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.RoomTypeMapper;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.RoomType;
import com.campus.space.service.SystemService;
import com.campus.space.vo.BookingRulesVo;
import com.campus.space.vo.ConfigCheckVo;
import com.campus.space.vo.DbHealthVo;
import com.campus.space.vo.HealthVo;
import com.campus.space.vo.RoomTypeRuleVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统级只读服务实现。第五阶段只做读取与自检，不写业务数据。
 */
@Service
public class SystemServiceImpl implements SystemService {

    private static final Logger log = LoggerFactory.getLogger(SystemServiceImpl.class);

    private final RoomTypeMapper roomTypeMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final DataSource dataSource;
    private final CampusProperties properties;
    private final Environment environment;
    private final String appVersion;

    public SystemServiceImpl(RoomTypeMapper roomTypeMapper,
                             CampusOperatingPolicyMapper policyMapper,
                             DataSource dataSource,
                             CampusProperties properties,
                             Environment environment,
                             @Value("${campus.app-version:0.5.0}") String appVersion) {
        this.roomTypeMapper = roomTypeMapper;
        this.policyMapper = policyMapper;
        this.dataSource = dataSource;
        this.properties = properties;
        this.environment = environment;
        this.appVersion = appVersion;
    }

    @Override
    public HealthVo health() {
        String profile = String.join(",", environment.getActiveProfiles());
        return new HealthVo(
                "UP",
                environment.getProperty("spring.application.name", "campus-space"),
                appVersion,
                LocalDateTime.now(),
                profile.isEmpty() ? "default" : profile,
                System.getProperty("java.version"));
    }

    @Override
    public DbHealthVo databaseHealth() {
        long start = System.nanoTime();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String catalog = connection.getCatalog();
            int tableCount = countTables(connection, catalog);
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            return new DbHealthVo(true, catalog, metaData.getDatabaseProductName(),
                    metaData.getDatabaseProductVersion(), tableCount, LocalDateTime.now(), elapsed, null);
        } catch (SQLException ex) {
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            log.warn("数据库连通性检查失败: state={}, message={}", ex.getSQLState(), ex.getMessage());
            return new DbHealthVo(false, null, null, null, 0, LocalDateTime.now(), elapsed,
                    "数据库不可用（" + safeReason(ex) + "），请检查数据库是否已启动、连接配置是否正确");
        }
    }

    @Override
    public ConfigCheckVo configCheck() {
        String profile = String.join(",", environment.getActiveProfiles());
        ConfigCheckVo vo = new ConfigCheckVo();
        vo.setActiveProfile(profile.isEmpty() ? "default" : profile);
        vo.setTimeZone(properties.getTimeZone());
        vo.setDeepseekApiKeyPresent(isPresent(properties.getDeepseek().getApiKey()));
        vo.setDeepseekModel(properties.getDeepseek().getModel());
        vo.setDeepseekBaseUrl(properties.getDeepseek().getBaseUrl());
        vo.setJwtSecretPresent(isPresent(properties.getJwt().getSecret()));
        vo.setPasswordSecretPresent(isPresent(properties.getPassword().getSecret()));
        vo.setPasswordKeyId(properties.getPassword().getKeyId());
        vo.setWechatAppIdPresent(isPresent(properties.getWechat().getAppId()));
        vo.setWechatAppSecretPresent(isPresent(properties.getWechat().getAppSecret()));

        List<String> missing = new ArrayList<>();
        if (!vo.isDeepseekApiKeyPresent()) {
            missing.add("DEEPSEEK_API_KEY（AI 助手不可用，普通预约不受影响）");
        }
        if (!vo.isJwtSecretPresent()) {
            missing.add("JWT_SECRET（登录令牌无法签发，第六阶段鉴权前必须配置）");
        }
        if (!vo.isPasswordSecretPresent()) {
            missing.add("PASSWORD_DERIVE_SECRET（开门密码无法派生）");
        }
        vo.setNote(missing.isEmpty() ? "关键配置均已提供（服务端不返回取值）"
                : "未配置：" + String.join("；", missing) + "。服务端只报告是否提供，不返回取值。");
        return vo;
    }

    @Override
    public BookingRulesVo bookingRules() {
        BookingRulesVo vo = new BookingRulesVo();
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy != null) {
            vo.setRestStart(policy.getRestStart());
            vo.setRestEnd(policy.getRestEnd());
            vo.setPolicyVersion(policy.getPolicyVersion());
            vo.setPolicyUpdatedAt(policy.getUpdatedAt());
        }
        List<RoomTypeRuleVo> rules = new ArrayList<>();
        for (RoomType type : roomTypeMapper.selectList(new QueryWrapper<RoomType>().orderByAsc("id"))) {
            RoomTypeRuleVo rule = new RoomTypeRuleVo();
            rule.setTypeCode(type.getTypeCode());
            rule.setTypeName(type.getTypeName());
            rule.setRequiresApproval(type.getRequiresApproval());
            rule.setMaxDurationMinutes(type.getMaxDurationMinutes());
            rule.setSlotMinutes(type.getSlotMinutes());
            rule.setMaxAdvanceDays(type.getMaxAdvanceDays());
            rule.setDailyLimit(type.getDailyLimit());
            rule.setCancelBeforeMinutes(type.getCancelBeforeMinutes());
            rule.setPasswordEarlyMinutes(type.getPasswordEarlyMinutes());
            rule.setCheckinDeadlineMinutes(type.getCheckinDeadlineMinutes());
            rule.setReceiptTtlSeconds(type.getReceiptTtlSeconds());
            rules.add(rule);
        }
        vo.setRoomTypes(rules);
        vo.setPendingNote("自习间按使用自然日计数并支持取消返还；活动室计数日期与返还条件的最终口径仍待确认，"
                + "本接口只返回配置值，不代表校验已实现。");
        vo.setQueriedAt(LocalDateTime.now());
        return vo;
    }

    private int countTables(Connection connection, String catalog) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = "
                + (catalog == null ? "DATABASE()" : "'" + catalog.replace("'", "") + "'");
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        }
    }

    private boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    private String safeReason(SQLException ex) {
        String state = ex.getSQLState();
        return (state == null ? "SQLState 未知" : "SQLState " + state);
    }
}
