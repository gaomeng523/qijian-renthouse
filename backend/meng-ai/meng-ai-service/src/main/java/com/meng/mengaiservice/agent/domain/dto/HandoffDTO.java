package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 转人工请求 */
@Data
public class HandoffDTO {

    /** 本人导购会话编号 */
    @NotNull @Positive
    private Long sessionId;

    /** 意向房源编号，空取会话关联房源 */
    @Positive
    private Long houseId;

    /** 指定接待账号，空则自动分配 */
    @Positive
    private Long targetId;
}
