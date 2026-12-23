package com.meng.mengorderservice.service;

import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;

/** 看房预约共用业务规则。 */
public interface IAppointmentService {

    /** 查询未来七天及目标区间未取消的预约。 */
    AppointmentConflictVO availability(AppointmentWindowDTO req);

    /** 为已核验身份的租客创建预约，返回预约编号。 */
    Long create(AgentAppointmentDTO req);
}
