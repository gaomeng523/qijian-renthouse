package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.util.StdConverter;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderservice.domain.entity.HouseAppointment;
import com.meng.mengorderservice.mapper.HouseAppointmentMapper;
import com.meng.mengorderservice.service.IAppointmentService;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 预约看房控制器
 */
@RestController
@RequestMapping("/appointment")
public class AppointmentController {

    private static final Map<String, String> STATUS_TITLES = Map.of(
            "CONFIRMED", "看房预约已确认", "COMPLETED", "已完成看房", "CANCELLED", "看房预约已取消");
    private static final DateTimeFormatter APPOINT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Resource
    private HouseAppointmentMapper appointmentMapper;

    @Resource
    private IAppointmentService appointmentService;

    @Resource
    private NotificationHelper notificationHelper;

    /**
     * 提交看房预约
     */
    @PostMapping("/create")
    @Transactional(rollbackFor = Exception.class)
    public R<Long> create(@RequestBody CreateReq req) {
        AgentAppointmentDTO appointment = new AgentAppointmentDTO();
        BeanUtils.copyProperties(req, appointment);
        return R.ok(appointmentService.create(appointment));
    }

    /**
     * 查询预约列表（租客传 userId，房东传 landlordId，管理端可不传查看全部）
     */
    @GetMapping("/list")
    public R<List<HouseAppointment>> list(
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "landlordId", required = false) Long landlordId,
            @RequestParam(value = "status", required = false) String status) {
        LambdaQueryWrapper<HouseAppointment> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(HouseAppointment::getUserId, userId);
        }
        if (landlordId != null) {
            wrapper.eq(HouseAppointment::getLandlordId, landlordId);
        }
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(HouseAppointment::getStatus, status);
        }
        wrapper.orderByDesc(HouseAppointment::getCreateTime);
        return R.ok(appointmentMapper.selectList(wrapper));
    }

    /**
     * 更新预约状态：CONFIRMED已确认 / COMPLETED已完成 / CANCELLED已取消
     */
    @PostMapping("/status")
    public R<Boolean> updateStatus(@RequestBody StatusReq req) {
        if (req.getId() == null || req.getStatus() == null || !STATUS_TITLES.containsKey(req.getStatus())) {
            throw new ServiceException("无效的预约ID或状态", ResultCode.INVALID_PARA.getCode());
        }
        HouseAppointment entity = appointmentMapper.selectById(req.getId());
        if (entity == null) {
            throw new ServiceException("预约记录不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        String oldStatus = entity.getStatus();
        String status = req.getStatus();
        boolean allowed = "PENDING".equals(oldStatus) && ("CONFIRMED".equals(status) || "CANCELLED".equals(status))
                || "CONFIRMED".equals(oldStatus) && ("COMPLETED".equals(status) || "CANCELLED".equals(status));
        if (!allowed || appointmentMapper.updateStatus(entity.getId(), oldStatus, status) != 1) {
            throw new ServiceException(ResultCode.APPOINTMENT_STATUS_ERROR);
        }
        String content = StringUtils.defaultString(entity.getHouseTitle());
        if (entity.getAppointTime() != null) {
            content += " · " + entity.getAppointTime().format(APPOINT_TIME);
        }
        notificationHelper.send(entity.getUserId(), "APPOINTMENT", entity.getId(), STATUS_TITLES.get(status), content);
        return R.ok(true);
    }

    /**
     * 兼容小程序的空格分隔时间和 ISO 日期时间
     */
    public static class AppointTimeConverter extends StdConverter<String, LocalDateTime> {

        @Override
        public LocalDateTime convert(String value) {
            return LocalDateTime.parse(value.replace(' ', 'T'));
        }
    }

    @Data
    public static class CreateReq {
        private Long houseId;
        private Long userId;
        private String userName;
        private String userPhone;
        @JsonDeserialize(converter = AppointTimeConverter.class)
        private LocalDateTime appointTime;
        private String remark;
    }

    @Data
    public static class StatusReq {
        private Long id;
        private String status;
    }
}
