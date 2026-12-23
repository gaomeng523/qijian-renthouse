package com.meng.mengorderapi.domain.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

/** 租客确认后的看房预约请求 */
@Data
public class AgentAppointmentDTO {

    /** 登录租客编号，必须与令牌一致 */
    @NotNull(message = "租客编号不能为空")
    @Positive
    private Long userId;

    /** 上架房源编号 */
    @NotNull(message = "房源编号不能为空")
    @Positive
    private Long houseId;

    /** 北京时间 yyyy-MM-dd HH:mm:ss，未来七天内 */
    @NotNull(message = "请选择看房时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime appointTime;

    /** 联系人昵称，空表示未填写 */
    @Size(max = 64)
    private String userName;

    /** 联系电话，空表示未填写 */
    @Size(max = 32)
    private String userPhone;

    /** 给管家的备注，空表示无备注 */
    @Size(max = 255)
    private String remark;
}
