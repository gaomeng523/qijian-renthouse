package com.meng.mengorderservice.controller;

import com.meng.mengorderservice.domain.entity.HouseAppointment;
import com.meng.mengorderservice.domain.entity.HouseRepair;
import com.meng.mengorderservice.mapper.HouseAppointmentMapper;
import com.meng.mengorderservice.mapper.HouseRepairMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatusNotificationTest {

    @Mock private HouseAppointmentMapper appointments;
    @Mock private HouseRepairMapper repairs;
    @Mock private NotificationHelper notifications;
    @InjectMocks private AppointmentController appointmentController;
    @InjectMocks private RepairController repairController;

    @ParameterizedTest
    @CsvSource({
            "PENDING, CONFIRMED, 看房预约已确认, 2027-01-10T09:05:45, 春江花月 · 2027-01-10 09:05",
            "CONFIRMED, COMPLETED, 已完成看房, 2027-01-10T15:30, 春江花月 · 2027-01-10 15:30",
            "PENDING, CANCELLED, 看房预约已取消, , 春江花月"
    })
    void sendsAppointmentNotice(String previous, String status, String title, LocalDateTime time, String content) {
        HouseAppointment visit = new HouseAppointment();
        visit.setId(1L);
        visit.setUserId(21L);
        visit.setHouseTitle("春江花月");
        visit.setAppointTime(time);
        visit.setStatus(previous);
        when(appointments.selectById(1L)).thenReturn(visit);
        when(appointments.updateStatus(1L, previous, status)).thenReturn(1);
        AppointmentController.StatusReq req = new AppointmentController.StatusReq();
        req.setId(1L);
        req.setStatus(status);

        appointmentController.updateStatus(req);

        verify(notifications).send(21L, "APPOINTMENT", 1L, title, content);
    }

    @ParameterizedTest
    @CsvSource({
            "REPAIR, PENDING, , 报修工单待处理, 楼道照明",
            "REPAIR, PROCESSING, 已安排上门, 报修工单处理中, 楼道照明 · 已安排上门",
            "COMPLAINT, RESOLVED, ' 已处理 ', 投诉工单已解决, 楼道照明 · 已处理",
            "SUGGEST, REJECTED, 暂不具备条件, 建议工单已驳回, 楼道照明 · 暂不具备条件",
            "OTHER, PROCESSING, '   ', 服务工单处理中, 楼道照明"
    })
    void sendsTicketNotice(String type, String status, String remark, String title, String content) {
        HouseRepair ticket = new HouseRepair();
        ticket.setId(2L);
        ticket.setUserId(21L);
        ticket.setType(type);
        ticket.setTitle("楼道照明");
        when(repairs.selectById(2L)).thenReturn(ticket);
        when(repairs.updateById(ticket)).thenReturn(1);
        RepairController.HandleReq req = new RepairController.HandleReq();
        req.setId(2L);
        req.setStatus(status);
        req.setHandleRemark(remark);

        repairController.handle(req);

        verify(notifications).send(21L, "REPAIR", 2L, title, content);
    }
}
