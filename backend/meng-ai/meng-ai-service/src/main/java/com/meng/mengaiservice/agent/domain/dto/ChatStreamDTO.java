package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 租客导购或租务咨询 */
@Data
public class ChatStreamDTO {

    /** 本人会话编号，空则新建，访客不保存 */
    @Positive
    private Long sessionId;

    /** GUIDE 导购，CONTRACT 租务规则 */
    @NotBlank @Pattern(regexp = "GUIDE|CONTRACT")
    private String scene = "GUIDE";

    /** 当前提问，最多 1000 字 */
    @NotBlank @Size(max = 1000)
    private String message;

    /** 详情页来源房源，空则沿用会话上下文 */
    @Positive
    private Long contextHouseId;
}
