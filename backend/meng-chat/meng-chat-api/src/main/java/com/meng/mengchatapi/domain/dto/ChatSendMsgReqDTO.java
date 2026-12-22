package com.meng.mengchatapi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 发送咨询消息请求 DTO（WebSocket 和 HTTP 备用接口共用）
 */
@Data
public class ChatSendMsgReqDTO {

    /**
     * 会话ID（可选；为空时自动根据 senderId/receiverId/houseId 查找或创建会话）
     */
    private Long sessionId;

    /**
     * 发送方用户ID
     */
    @NotNull(message = "发送方用户ID不能为空")
    private Long senderId;

    /**
     * 发送方昵称
     */
    private String senderName;

    /**
     * 接收方用户ID
     */
    @NotNull(message = "接收方用户ID不能为空")
    private Long receiverId;

    /**
     * 接收方昵称（自动建会话时使用）
     */
    private String receiverName;

    /**
     * 关联房源ID（可选）
     */
    private Long houseId;

    /**
     * 消息类型：TEXT / IMAGE / HOUSE_CARD（默认 TEXT）
     */
    private String msgType = "TEXT";

    /**
     * 消息内容
     */
    @NotBlank(message = "消息内容不能为空")
    private String content;
}
