package com.campus.space;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 校园空间预约与门禁管理系统后端入口。
 *
 * <p>第五阶段仅搭建可启动、可连库的基础工程；业务接口在第六阶段按模块实现。
 * 排除 Spring Boot 默认的内存用户自动配置：第六阶段将按契约实现 JWT 鉴权，
 * 避免启动日志出现与项目无关的随机口令。</p>
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@MapperScan("com.campus.space.mapper")
@EnableScheduling
public class CampusSpaceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusSpaceApplication.class, args);
    }
}
