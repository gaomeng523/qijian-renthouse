package com.meng.mengchatapi.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 咨询消息 VO
 */
@Data
public class ChatMessageVO {

    private Long id;

    private Long sessionId;

    private Long senderId;

    private String senderFrom;

    private String senderName;

    private Long receiverId;

    private Long houseId;

    private String msgType;

    private String content;

    private Integer isRead;

    private LocalDateTime createTime;
}
