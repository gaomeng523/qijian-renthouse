package com.meng.mengaiservice.profile.domain.dto;

import lombok.Data;


/** 异步提取任务，仅发送编号 */
@Data
public class ProfileTaskDTO {

    /** 登录租客编号 */
    private Long userId;

    /** 已完成导购会话编号 */
    private Long sessionId;
}
