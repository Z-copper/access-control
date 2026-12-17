package com.campus.space.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.dto.AiChatDto;
import com.campus.space.mapper.ViolationRecordMapper;
import com.campus.space.pojo.ViolationRecord;
import com.campus.space.security.LoginUser;
import com.campus.space.service.impl.AiServiceImpl;
import com.campus.space.vo.AiAnswerVo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** AI 咨询的分页语义与数据处理异常检查。 */
@ExtendWith(MockitoExtension.class)
class AiServiceImplTest {

    @Mock
    private DeepSeekClient deepSeekClient;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ViolationRecordMapper violationMapper;

    @InjectMocks
    private AiServiceImpl aiService;

    @BeforeEach
    void setUp() {
        LoginUser user = new LoginUser(1L, "student", "测试学生", List.of("STUDENT"),
                "test-jti", 0, LocalDateTime.now().plusHours(1));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        doAnswer(invocation -> invocation.getArgument(0)).when(violationMapper)
                .selectPage(org.mockito.ArgumentMatchers.<Page<ViolationRecord>>any(),
                        org.mockito.ArgumentMatchers.<Wrapper<ViolationRecord>>any());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void serializationFailureDoesNotPretendThereAreNoRecords() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("test") { });

        assertThatThrownBy(() -> aiService.chat(violationQuery()))
                .isInstanceOf(BusinessException.class)
                .hasMessage("咨询数据处理失败，请稍后重试");
        verifyNoInteractions(deepSeekClient);
    }

    @Test
    void modelReceivesCurrentPageScopeAndReservationStatusMeaning() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenReturn("[]");
        when(deepSeekClient.complete(anyString(), anyString())).thenReturn("当前页没有记录");

        AiAnswerVo answer = aiService.chat(violationQuery());

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(deepSeekClient).complete(systemPrompt.capture(), userPrompt.capture());
        assertThat(systemPrompt.getValue()).contains("分页数据仅代表当前页", "PENDING表示待使用");
        assertThat(userPrompt.getValue()).contains("仅第 2 页", "每页最多 10 条");
        assertThat(answer.getSource()).isEqualTo("MY_VIOLATIONS");
    }

    @Test
    void emptySecondPageFallbackDoesNotClaimAllRecordsAreEmpty() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenReturn("[]");
        when(deepSeekClient.complete(anyString(), anyString()))
                .thenThrow(new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE));

        AiAnswerVo answer = aiService.chat(violationQuery());

        assertThat(answer.isDegraded()).isTrue();
        assertThat(answer.getAnswer()).contains("当前页没有本人违约记录");
    }

    private AiChatDto violationQuery() {
        AiChatDto dto = new AiChatDto();
        dto.setMessage("我的违约记录");
        dto.setIntent("MY_VIOLATIONS");
        dto.setPage(2);
        dto.setPageSize(10);
        return dto;
    }
}
