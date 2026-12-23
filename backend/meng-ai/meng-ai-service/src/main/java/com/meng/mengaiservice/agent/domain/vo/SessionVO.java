package com.meng.mengaiservice.agent.domain.vo;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** 本人 AI 会话摘要 */
@Data
public class SessionVO {

    /** 会话编号 */
    private Long id;

    /** 所属租客编号 */
    private Long userId;

    /** 首轮提问摘要 */
    private String title;

    /** GUIDE 导购，CONTRACT 合同 */
    private String scene;

    /** 关联房源，空表示未指定 */
    private Long contextHouseId;

    /** 人工会话编号，空表示未转接 */
    private Long handoffSessionId;

    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 最后活跃时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
