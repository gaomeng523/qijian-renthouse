package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** 服务端保存的待确认预约 */
@Data
public class AppointmentDraftDTO {

    /** 已验证的本人编号 */
    private Long userId;

    /** 所属导购会话编号 */
    private Long sessionId;

    /** 确认卡所在助手消息编号 */
    private Long messageId;

    /** 上架房源编号 */
    private Long houseId;

    /** 提出预约时的房源标题 */
    private String houseTitle;

    /** 北京时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime appointTime;

    /** 联系人昵称 */
    private String userName;

    /** 联系电话，空时需补充 */
    private String userPhone;

    /** 预约备注，空表示无备注 */
    private String remark;
}
