package com.campus.space.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 接口文档配置，地址：/swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI campusOpenApi(@Value("${server.port:8080}") int port) {
        return new OpenAPI()
                .info(new Info()
                        .title("校园空间预约与门禁管理系统 API")
                        .description("第五阶段基础工程：健康检查、配置自检与只读规则桩；业务接口在第六阶段实现。")
                        .version("0.5.0")
                        .license(new License().name("毕业设计用途")))
                .servers(List.of(new Server().url("http://127.0.0.1:" + port).description("本地开发")));
    }
}
