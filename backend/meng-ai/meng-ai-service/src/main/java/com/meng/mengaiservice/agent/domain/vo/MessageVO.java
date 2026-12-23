package com.meng.mengaiservice.agent.domain.vo;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** 租客本人可见的会话历史 */
@Data
public class MessageVO {

    /** 消息编号 */
    private Long id;

    /** 会话编号 */
    private Long sessionId;

    /** USER 租客，ASSISTANT 助手 */
    private String role;

    /** 消息原文 */
    private String content;

    /** 事件名到卡片内容的 JSON 字符串，无卡片时为空 */
    private String cardsJson;

    /** 调用追踪号 */
    private String traceId;

    /** 发送时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
