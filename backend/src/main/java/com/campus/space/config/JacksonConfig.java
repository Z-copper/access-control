package com.campus.space.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.TimeZone;

/**
 * 时间序列化约定：数据库 DATETIME(3) 按北京时间保存，接口输出带 +08:00 偏移的 ISO 8601。
 *
 * <p>自行提供 ObjectMapper Bean 以保证自定义时间序列化器稳定生效
 * （Spring Boot 的 JacksonAutoConfiguration 检测到该 Bean 后不再构建默认实例）。</p>
 */
@Configuration
public class JacksonConfig {

    public static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Bean
    @Primary
    public ObjectMapper campusObjectMapper() {
        SimpleModule campusTimeModule = new SimpleModule("campus-time");
        campusTimeModule.addSerializer(LocalDateTime.class, new BeijingLocalDateTimeSerializer());
        campusTimeModule.addDeserializer(LocalDateTime.class, new BeijingLocalDateTimeDeserializer());
        campusTimeModule.addSerializer(LocalDate.class, new BeijingLocalDateSerializer());

        // 标准 JavaTimeModule 先注册，自定义模块后注册以覆盖其默认行为
        return Jackson2ObjectMapperBuilder.json()
                .timeZone(TimeZone.getTimeZone(BEIJING))
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .modulesToInstall(new JavaTimeModule(), campusTimeModule)
                .build();
    }

    /** 输出形如 2026-12-15T10:00:00+08:00，含毫秒时输出 2026-12-15T10:00:00.123+08:00。 */
    public static class BeijingLocalDateTimeSerializer extends JsonSerializer<LocalDateTime> {
        private static final DateTimeFormatter SECOND_FORMAT =
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
        private static final DateTimeFormatter MILLIS_FORMAT =
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

        @Override
        public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            java.time.OffsetDateTime offsetTime = value.atZone(BEIJING).toOffsetDateTime();
            gen.writeString(value.getNano() == 0
                    ? SECOND_FORMAT.format(offsetTime)
                    : MILLIS_FORMAT.format(offsetTime));
        }
    }

    /**
     * 接受带偏移的时间并按同一时刻换算为北京时间；
     * 缺少偏移时按 Asia/Shanghai 解释，便于本地测试。
     */
    public static class BeijingLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String text = parser.getText();
            if (text == null || text.isBlank()) {
                return null;
            }
            String value = text.trim();
            try {
                return OffsetDateTime.parse(value).atZoneSameInstant(BEIJING).toLocalDateTime();
            } catch (DateTimeParseException ignored) {
                try {
                    return LocalDateTime.parse(value);
                } catch (DateTimeParseException ex) {
                    throw new IOException("时间格式应为 ISO 8601，例如 2026-12-15T10:00:00+08:00", ex);
                }
            }
        }
    }

    /** 日期输出 yyyy-MM-dd。 */
    public static class BeijingLocalDateSerializer extends JsonSerializer<LocalDate> {
        @Override
        public void serialize(LocalDate value, JsonGenerator gen, SerializerProvider provider) throws IOException {
            gen.writeString(DATE.format(value));
        }
    }
}
