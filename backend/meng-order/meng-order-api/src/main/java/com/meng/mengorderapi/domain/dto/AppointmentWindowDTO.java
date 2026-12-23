package com.meng.mengorderapi.domain.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

/** 档期预检，起止均为空时查询未来七天 */
@Data
public class AppointmentWindowDTO {

    /** 登录租客编号，必须与令牌一致 */
    @NotNull(message = "租客编号不能为空")
    @Positive
    private Long userId;

    /** 上架房源编号 */
    @NotNull(message = "房源编号不能为空")
    @Positive
    private Long houseId;

    /** 包含起点，北京时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /** 不含终点，北京时间 yyyy-MM-dd HH:mm:ss，缺省查询起点所在秒 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
