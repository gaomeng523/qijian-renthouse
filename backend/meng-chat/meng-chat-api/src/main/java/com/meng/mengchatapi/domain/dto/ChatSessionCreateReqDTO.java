package com.meng.mengchatapi.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 创建或获取咨询会话请求 DTO
 */
@Data
public class ChatSessionCreateReqDTO {

    /**
     * 咨询方用户ID（C端租客）
     */
    @NotNull(message = "咨询方用户ID不能为空")
    private Long userId;

    /**
     * 咨询方昵称
     */
    private String userName;

    /**
     * 接收方用户ID（房东/顾问/客服）
     */
    @NotNull(message = "接收方用户ID不能为空")
    private Long targetId;

    /**
     * 接收方昵称
     */
    private String targetName;

    /**
     * 关联房源ID（可选）
     */
    private Long houseId;

    /**
     * 关联房源标题（可选，为空且传入 houseId 时自动调用 meng-house 补全）
     */
    private String houseTitle;
}
