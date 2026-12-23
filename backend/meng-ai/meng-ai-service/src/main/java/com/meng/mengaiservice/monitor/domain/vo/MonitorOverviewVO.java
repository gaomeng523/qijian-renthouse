package com.meng.mengaiservice.monitor.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** AI 调用总览 */
@Data
public class MonitorOverviewVO {

    /** 今日请求量，含降级及失败 */
    private long todayRequests;

    /** 累计请求量 */
    private long totalRequests;

    /** 累计输入 Token 数 */
    private long promptTokens;

    /** 累计输出 Token 数 */
    private long completionTokens;

    /** 累计 Token 总数 */
    private long totalTokens;

    /** 累计预估费用，人民币元 */
    private BigDecimal estimatedCost;

    /** 平均首字延时，毫秒，无首字样本时为空 */
    private BigDecimal avgTtftMs;

    /** 平均总耗时，毫秒，无样本时为空 */
    private BigDecimal avgLatencyMs;

    /** 工具实际调用次数 */
    private long toolCount;

    /** 失败工具次数 */
    private long failedTools;

    /** 工具成功率，百分数，零调用时为空 */
    private BigDecimal toolSuccessRate;

    /** 各场景累计请求数 */
    private Map<String, Long> scenes;

    /** 最近七个自然日的调用趋势，升序 */
    private List<DailyUsageVO> trends;
}
