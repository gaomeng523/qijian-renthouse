package com.meng.mengorderservice.controller;

import com.meng.mengcommondomain.domain.R;
import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import com.meng.mengorderapi.domain.vo.LeaseSummaryVO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import com.meng.mengorderservice.mapper.RentalOrderMapper;
import com.meng.mengorderservice.service.IAppointmentService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/** AI 内部订单接口，按实际请求令牌校验租客归属。 */
@RestController
public class OrderAgentController implements OrderAgentFeignClient {

    @Resource
    private TokenService tokenService;

    @Resource
    private IAppointmentService appointmentService;

    @Resource
    private RentalOrderMapper orderMapper;

    /** 预检当前租客档期。 */
    @Override
    public R<AppointmentConflictVO> availability(String authorization, AppointmentWindowDTO req) {
        checkTenant(req.getUserId());
        return R.ok(appointmentService.availability(req));
    }

    /** 提交本人未来七天内的看房预约。 */
    @Override
    public R<Long> createAppointment(String authorization, AgentAppointmentDTO req) {
        checkTenant(req.getUserId());
        if (req.getAppointTime() == null || !req.getAppointTime().isBefore(LocalDateTime.now().plusDays(7))) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        return R.ok(appointmentService.create(req));
    }

    /** 返回当前租客本人的租约摘要。 */
    @Override
    public R<List<LeaseSummaryVO>> leases(String authorization, Long userId) {
        checkTenant(userId);
        return R.ok(orderMapper.selectTenantLeases(userId));
    }

    private void checkTenant(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        LoginUserDTO user = tokenService.getLoginUser();
        if (user == null || !"app".equals(user.getUserFrom()) || !userId.equals(user.getUserId())) {
            throw new ServiceException(ResultCode.ACCESS_DENIED);
        }
    }
}
