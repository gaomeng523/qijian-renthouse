package com.meng.mengorderapi.feign;

import com.meng.mengcommondomain.domain.R;
import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import com.meng.mengorderapi.domain.vo.LeaseSummaryVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

/** AI 服务内部调用，首参透传登录租客的 Authorization 请求头。 */
@FeignClient(contextId = "orderAgentFeignClient", value = "meng-order")
public interface OrderAgentFeignClient {

    /** 校验指定时间段并列出未来七天的房源与本人档期。 */
    @PostMapping("/internal/agent/availability")
    R<AppointmentConflictVO> availability(@RequestHeader("Authorization") String authorization,
                                          @Valid @RequestBody AppointmentWindowDTO req);

    /** 确认后代本人提交看房申请，返回待确认预约编号。 */
    @PostMapping("/internal/agent/appointment")
    R<Long> createAppointment(@RequestHeader("Authorization") String authorization,
                              @Valid @RequestBody AgentAppointmentDTO req);

    /** 仅查询本人待支付及生效中的租约。 */
    @GetMapping("/internal/agent/leases")
    R<List<LeaseSummaryVO>> leases(@RequestHeader("Authorization") String authorization,
                                   @RequestParam("userId") Long userId);
}
