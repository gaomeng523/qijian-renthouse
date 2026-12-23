package com.meng.mengaiservice.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengaiservice.monitor.domain.vo.DailyUsageVO;
import com.meng.mengaiservice.monitor.domain.vo.MonitorOverviewVO;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 统计各场景用量与工具结果，仅聚合业务指标。 */
public interface InvocationLogMapper extends BaseMapper<InvocationLog> {

    /** 直接在数据库累计，工具按实际执行次数计数。 */
    @Select("""
            SELECT COUNT(*) total_requests, COUNT(IF(create_time >= CURDATE(),1,NULL)) today_requests,
                SUM(prompt_tokens) prompt_tokens, SUM(completion_tokens) completion_tokens,
                SUM(total_tokens) total_tokens, COALESCE(SUM(estimated_cost),0) estimated_cost,
                ROUND(AVG(ttft_ms),2) avg_ttft_ms, ROUND(AVG(total_latency_ms),2) avg_latency_ms,
                SUM(IF(tools_called='',0,1+LENGTH(tools_called)-LENGTH(REPLACE(tools_called,',','')))) tool_count,
                SUM(LENGTH(tools_called)-LENGTH(REPLACE(tools_called,'!',''))) failed_tools
            FROM ai_invocation_log
            """)
    MonitorOverviewVO totals();

    /** 各场景请求量，复用实体投影中的场景与编号计数列。 */
    @Select("SELECT scene, COUNT(*) AS id FROM ai_invocation_log GROUP BY scene")
    List<InvocationLog> scenes();

    /** 最近七天每日用量。 */
    @Select("""
            SELECT DATE(create_time) AS day, COUNT(*) requests, SUM(total_tokens) total_tokens
            FROM ai_invocation_log WHERE create_time >= CURDATE() - INTERVAL 6 DAY GROUP BY DATE(create_time)
            """)
    List<DailyUsageVO> trends();
}
