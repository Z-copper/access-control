package com.campus.space.service;

import com.campus.space.vo.BookingRulesVo;
import com.campus.space.vo.ConfigCheckVo;
import com.campus.space.vo.DbHealthVo;
import com.campus.space.vo.HealthVo;

/**
 * 系统级只读服务：健康检查、数据库连通性、配置自检与规则桩。
 */
public interface SystemService {

    HealthVo health();

    DbHealthVo databaseHealth();

    ConfigCheckVo configCheck();

    BookingRulesVo bookingRules();
}
