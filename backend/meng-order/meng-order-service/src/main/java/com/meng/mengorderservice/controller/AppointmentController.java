package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.util.StdConverter;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.mengorderservice.domain.entity.HouseAppointment;
import com.meng.mengorderservice.mapper.HouseAppointmentMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 预约看房控制器
 */
@RestController
@RequestMapping("/appointment")
public class AppointmentController {

    private static final Set<String> VALID_STATUSES = Set.of("CONFIRMED", "COMPLETED", "CANCELLED");

    @Resource
    private HouseAppointmentMapper appointmentMapper;

    @Resource
    private NotificationHelper notificationHelper;

    /**
     * 提交看房预约
     */
    @PostMapping("/create")
    @Transactional(rollbackFor = Exception.class)
    public R<Long> create(@RequestBody CreateReq req) {
        if (req.getHouseId() == null || req.getUserId() == null || req.getAppointTime() == null) {
            throw new ServiceException("houseId、userId、appointTime 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        LocalDateTime appointTime = req.getAppointTime().withNano(0);
        if (!appointTime.isAfter(LocalDateTime.now())) {
            throw new ServiceException("预约时间必须晚于当前时间", ResultCode.INVALID_PARA.getCode());
        }
        HouseInfoDTO house = appointmentMapper.selectHouseForUpdate(req.getHouseId());
        if (house == null || !HouseConstants.STATUS_UP.equals(house.getStatus())) {
            throw new ServiceException("房源不存在或已下架，无法预约", ResultCode.HOUSE_STATUS_ERROR.getCode());
        }
        Long count = appointmentMapper.selectCount(new LambdaQueryWrapper<HouseAppointment>()
                .eq(HouseAppointment::getHouseId, req.getHouseId())
                .eq(HouseAppointment::getUserId, req.getUserId())
                .eq(HouseAppointment::getAppointTime, appointTime)
                .in(HouseAppointment::getStatus, "PENDING", "CONFIRMED"));
        if (count > 0) {
            throw new ServiceException(ResultCode.APPOINTMENT_REPEAT);
        }

        HouseAppointment entity = new HouseAppointment();
        entity.setHouseId(req.getHouseId());
        entity.setUserId(req.getUserId());
        entity.setUserName(StringUtils.defaultString(req.getUserName()));
        entity.setUserPhone(StringUtils.defaultString(req.getUserPhone()));
        entity.setAppointTime(appointTime);
        entity.setRemark(StringUtils.defaultString(req.getRemark()));
        entity.setStatus("PENDING");
        entity.setHouseTitle(house.getTitle());
        entity.setLandlordId(house.getLandlordId());

        if (appointmentMapper.insert(entity) != 1) {
            throw new ServiceException("创建预约失败");
        }
        notificationHelper.send(entity.getLandlordId(), "APPOINTMENT", entity.getId(),
                "收到新的看房预约", "租客预约查看房源：" + StringUtils.defaultString(entity.getHouseTitle()));
        return R.ok(entity.getId());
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
        if (req.getId() == null || req.getStatus() == null || !VALID_STATUSES.contains(req.getStatus())) {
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
        notificationHelper.send(entity.getUserId(), "APPOINTMENT", entity.getId(),
                "看房预约状态更新", "您的预约（" + StringUtils.defaultString(entity.getHouseTitle()) + "）状态已更新为：" + status);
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
