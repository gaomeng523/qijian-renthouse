package com.meng.mengaiservice.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.meng.mengaiservice.monitor.domain.dto.LogQueryDTO;
import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengaiservice.monitor.domain.vo.*;
import com.meng.mengaiservice.monitor.mapper.InvocationLogMapper;
import com.meng.mengaiservice.monitor.service.*;
import com.meng.mengcommoncore.domain.dto.BasePageDTO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.exception.ServiceException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * 汇总调用审计、场景分布和用量趋势。对话、向量和重排采用各自的每百万 Token 人民币单价，
 * 其中对话输入与输出分开计价。费用是按本地配置计算的估值，审计失败不改变本轮业务结果。
 */
@Slf4j
@Service
public class MonitorServiceImpl implements IMonitorService {

    @Value("${ai.billing.input-per-million:0.8}")
    private BigDecimal inputPrice;

    @Value("${ai.billing.output-per-million:2}")
    private BigDecimal outputPrice;

    @Value("${ai.billing.embedding-per-million:0.5}")
    private BigDecimal embeddingPrice;

    @Value("${ai.billing.rerank-per-million:0.8}")
    private BigDecimal rerankPrice;

    @Resource
    private InvocationLogMapper mapper;

    /** 审计写入异常不影响主业务。 */
    @Override
    public void finish(InvocationTrace trace) {
        InvocationLog row = trace.getRow();
        row.setTotalLatencyMs(trace.elapsed());
        try {
            // 1. promptTokens 已包含向量和重排输入，先扣除两者才能得到纯对话输入，避免重复计费。
            int chatInput = row.getPromptTokens() - trace.getEmbeddingTokens() - trace.getRerankTokens();
            // 2. 各项先按单价加权求和，再用 movePointLeft(6) 除以一百万，最后统一四舍五入到小数点后六位。
            row.setEstimatedCost(inputPrice.multiply(BigDecimal.valueOf(chatInput))
                    .add(embeddingPrice.multiply(BigDecimal.valueOf(trace.getEmbeddingTokens())))
                    .add(rerankPrice.multiply(BigDecimal.valueOf(trace.getRerankTokens())))
                    .add(outputPrice.multiply(BigDecimal.valueOf(row.getCompletionTokens())))
                    .movePointLeft(6).setScale(6, RoundingMode.HALF_UP));
            mapper.insert(row);
        } catch (RuntimeException e) {
            log.warn("审计写入失败 traceId={} 原因={}", row.getTraceId(), e.getClass().getSimpleName());
        }
    }

    /** 汇总请求量，补齐空日期及未发生的场景。 */
    @Override
    public MonitorOverviewVO overview() {
        // 1. 统计工具调用与场景分布
        MonitorOverviewVO result = mapper.totals();
        if (result.getToolCount() > 0) {
            result.setToolSuccessRate(BigDecimal.valueOf(result.getToolCount() - result.getFailedTools())
                    .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(result.getToolCount()), 2, RoundingMode.HALF_UP));
        }
        Map<String, Long> scenes = new LinkedHashMap<>();
        for (String scene : List.of("CHAT_GUIDE", "CONTRACT_RAG", "PROFILE_EXTRACT", "RAG_DEBUG")) {
            scenes.put(scene, 0L);
        }
        mapper.scenes().forEach(item -> scenes.put(item.getScene(), item.getId()));
        result.setScenes(scenes);
        // 2. 按自然日补零
        Map<LocalDate, DailyUsageVO> days = new TreeMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            DailyUsageVO day = new DailyUsageVO();
            day.setDay(today.minusDays(i));
            days.put(day.getDay(), day);
        }
        // replace 只覆盖预先填好的七天，TreeMap 按日期升序输出，缺数据的日期保留零值。
        mapper.trends().forEach(day -> days.replace(day.getDay(), day));
        result.setTrends(List.copyOf(days.values()));
        return result;
    }

    /** 过滤条件全部使用绑定参数，分页限制在 100 条内。 */
    @Override
    public BasePageVO<InvocationLog> logs(LogQueryDTO query) {
        Integer size = query.getPageSize();
        Integer page = query.getPageNo();
        if (size == null || size < 1 || size > 100 || page == null || page < 1 || page > 10000000) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        String key = query.getKeyword();
        var filter = new LambdaQueryWrapper<InvocationLog>()
                .eq(StringUtils.isNotBlank(query.getScene()), InvocationLog::getScene, query.getScene())
                .eq(StringUtils.isNotBlank(query.getStatus()), InvocationLog::getStatus, query.getStatus())
                .eq(query.getUserId() != null, InvocationLog::getUserId, query.getUserId())
                .and(StringUtils.isNotBlank(key), w -> w.like(InvocationLog::getTraceId, key)
                        .or().like(InvocationLog::getModelName, key).or().like(InvocationLog::getToolsCalled, key)
                        .or().like(InvocationLog::getErrorMsg, key));
        BasePageVO<InvocationLog> result = new BasePageVO<>();
        int total = Math.toIntExact(mapper.selectCount(filter));
        result.setTotals(total);
        result.setTotalPages(BasePageDTO.calculateTotalPages(total, size));
        result.setList(mapper.selectList(filter.orderByDesc(InvocationLog::getId)
                .last("LIMIT " + query.getOffset() + "," + size)));
        return result;
    }
}
