package com.meng.mengaiservice.monitor.service.impl;

import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengaiservice.monitor.domain.vo.MonitorOverviewVO;
import com.meng.mengaiservice.monitor.mapper.InvocationLogMapper;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 监控统计分母、空日期、工具异常以及多模型费用验证。 */
class MonitorServiceImplTest {

    private final InvocationLogMapper mapper = mock(InvocationLogMapper.class);
    private final MonitorServiceImpl service = new MonitorServiceImpl();

    @Test
    void calculatesRateAndFillsMissingDays() {
        ReflectionTestUtils.setField(service, "mapper", mapper);
        var totals = new MonitorOverviewVO();
        totals.setToolCount(4);
        totals.setFailedTools(1);
        when(mapper.totals()).thenReturn(totals);
        InvocationLog group = new InvocationLog();
        group.setScene("RAG_DEBUG");
        group.setId(2L);
        when(mapper.scenes()).thenReturn(List.of(group));
        var overview = service.overview();
        assertThat(overview.getTrends()).hasSize(7);
        assertThat(overview.getScenes()).containsEntry("RAG_DEBUG", 2L).containsEntry("CHAT_GUIDE", 0L);
        assertThat(overview.getToolSuccessRate()).isEqualByComparingTo("75");
    }

    @Test
    void accountsForToolErrorsAndSeparatePrices() {
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "inputPrice", new BigDecimal("0.8"));
        ReflectionTestUtils.setField(service, "outputPrice", new BigDecimal("2"));
        ReflectionTestUtils.setField(service, "embeddingPrice", new BigDecimal("0.5"));
        ReflectionTestUtils.setField(service, "rerankPrice", new BigDecimal("0.8"));
        var trace = new InvocationTrace("CHAT_GUIDE", 1L, 2L);
        trace.getRow().setPromptTokens(100);
        trace.getRow().setCompletionTokens(10);
        trace.addEmbedding(100);
        trace.addRerank(100);
        trace.tool("searchHouses", () -> 1);
        assertThatThrownBy(() -> trace.tool("compareHouses", () -> {
            throw new IllegalArgumentException();
        })).isInstanceOf(IllegalArgumentException.class);
        service.finish(trace);
        verify(mapper).insert(trace.getRow());
        assertThat(trace.getRow().getEstimatedCost()).isEqualByComparingTo("0.000230");
        assertThat(trace.getRow().getToolsCalled()).isEqualTo("searchHouses,!compareHouses");
    }
}
