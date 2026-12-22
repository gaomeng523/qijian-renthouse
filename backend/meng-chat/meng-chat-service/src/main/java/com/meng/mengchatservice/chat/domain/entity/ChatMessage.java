package com.meng.mengchatservice.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 在线咨询消息记录表实体
 */
@Data
@TableName("chat_message")
public class ChatMessage {

    @TableId(type = IdType.AUTO)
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
