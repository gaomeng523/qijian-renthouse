package com.meng.mengaiservice.monitor.service;

import com.meng.mengaiservice.monitor.domain.dto.LogQueryDTO;
import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengaiservice.monitor.domain.vo.MonitorOverviewVO;
import com.meng.mengcommondomain.domain.vo.BasePageVO;

/** 审计写入与后台查询。 */
public interface IMonitorService {

    /** 记录一次结束的调用。 */
    void finish(InvocationTrace trace);

    /** 汇总用户调用与消耗。 */
    MonitorOverviewVO overview();

    /** 分页读取已脱敏的审计日志。 */
    BasePageVO<InvocationLog> logs(LogQueryDTO query);
}
