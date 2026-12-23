package com.meng.mengaiservice.monitor.controller;

import com.meng.mengaiservice.monitor.domain.dto.LogQueryDTO;
import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengaiservice.monitor.domain.vo.MonitorOverviewVO;
import com.meng.mengaiservice.monitor.service.IMonitorService;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 运营端模型监控，统一经过管理员拦截器。 */
@RestController
@RequestMapping("/admin/monitor")
public class AiMonitorAdminController {

    @Resource
    private IMonitorService monitor;

    /** 获取累计数据和近七日趋势。 */
    @GetMapping("/overview")
    public R<MonitorOverviewVO> overview() {
        return R.ok(monitor.overview());
    }

    /** 分页查看审计流水。 */
    @GetMapping("/logs")
    public R<BasePageVO<InvocationLog>> logs(@Validated LogQueryDTO query) {
        return R.ok(monitor.logs(query));
    }
}
