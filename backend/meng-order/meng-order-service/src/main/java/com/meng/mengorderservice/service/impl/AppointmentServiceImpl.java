package com.meng.mengorderservice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.mengorderservice.domain.entity.HouseAppointment;
import com.meng.mengorderservice.mapper.HouseAppointmentMapper;
import com.meng.mengorderservice.service.IAppointmentService;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 看房档期预检及事务内预约写入。 */
@Service
public class AppointmentServiceImpl implements IAppointmentService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private HouseAppointmentMapper appointmentMapper;

    @Resource
    private NotificationHelper notificationHelper;

    /** 预约表只存开始时间，按秒判断左闭右开区间。 */
    @Override
    public AppointmentConflictVO availability(AppointmentWindowDTO req) {
        // 1. 校验未来七天内的查询区间
        LocalDateTime now = LocalDateTime.now().withNano(0);
        LocalDateTime limit = now.plusDays(7);
        LocalDateTime start = req.getStartTime() == null ? now : req.getStartTime();
        LocalDateTime end = req.getEndTime();
        if (start.isBefore(now) || !start.isBefore(limit)) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        if (end == null) {
            end = req.getStartTime() == null ? limit : start.plusSeconds(1);
        }
        if (!end.isAfter(start) || end.isAfter(limit)) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        if (appointmentMapper.countAvailable(req.getHouseId()) == 0) {
            throw new ServiceException(ResultCode.HOUSE_STATUS_ERROR);
        }

        // 2. 只取时间，分别计算房源与本人冲突
        List<LocalDateTime> house = times(req, now, limit, true);
        List<LocalDateTime> user = times(req, now, limit, false);
        AppointmentConflictVO result = new AppointmentConflictVO();
        result.setHouseTimes(house.stream().map(TIME::format).toList());
        result.setUserTimes(user.stream().map(TIME::format).toList());
        result.setHouseConflict(conflicts(house, start, end));
        result.setUserConflict(conflicts(user, start, end));
        return result;
    }

    /** 共用房态校验、预约落库与通知事务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AgentAppointmentDTO req) {
        // 1. 校验预约必填项与时间
        if (req.getHouseId() == null || req.getUserId() == null || req.getAppointTime() == null) {
            throw new ServiceException("houseId、userId、appointTime 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        LocalDateTime appointTime = req.getAppointTime().withNano(0);
        if (!appointTime.isAfter(LocalDateTime.now())) {
            throw new ServiceException("预约时间必须晚于当前时间", ResultCode.INVALID_PARA.getCode());
        }
        // 2. 先锁本人，再锁房源，重新检查提交瞬间的房态与档期
        if (appointmentMapper.lockTenant(req.getUserId()) == null) {
            throw new ServiceException(ResultCode.DATA_NOT_FOUND);
        }
        HouseInfoDTO house = appointmentMapper.selectHouseForUpdate(req.getHouseId());
        if (house == null || !HouseConstants.STATUS_UP.equals(house.getStatus())) {
            throw new ServiceException("房源不存在或已下架，无法预约", ResultCode.HOUSE_STATUS_ERROR.getCode());
        }
        Long count = appointmentMapper.selectCount(new LambdaQueryWrapper<HouseAppointment>()
                .eq(HouseAppointment::getUserId, req.getUserId())
                .eq(HouseAppointment::getAppointTime, appointTime)
                .ne(HouseAppointment::getStatus, "CANCELLED"));
        if (count > 0) {
            throw new ServiceException("本人该时段已有预约", ResultCode.APPOINTMENT_REPEAT.getCode());
        }

        // 3. 保存房源快照并通知房东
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
        return entity.getId();
    }

    private boolean conflicts(List<LocalDateTime> times, LocalDateTime start, LocalDateTime end) {
        return times.stream().anyMatch(time -> !time.isBefore(start) && time.isBefore(end));
    }

    private List<LocalDateTime> times(AppointmentWindowDTO req, LocalDateTime now, LocalDateTime limit, boolean house) {
        return appointmentMapper.selectList(new LambdaQueryWrapper<HouseAppointment>()
                        .select(HouseAppointment::getAppointTime)
                        .eq(house, HouseAppointment::getHouseId, req.getHouseId())
                        .eq(!house, HouseAppointment::getUserId, req.getUserId())
                        .ne(HouseAppointment::getStatus, "CANCELLED")
                        .ge(HouseAppointment::getAppointTime, now)
                        .lt(HouseAppointment::getAppointTime, limit)
                        .orderByAsc(HouseAppointment::getAppointTime))
                .stream().map(HouseAppointment::getAppointTime).distinct().toList();
    }
}
