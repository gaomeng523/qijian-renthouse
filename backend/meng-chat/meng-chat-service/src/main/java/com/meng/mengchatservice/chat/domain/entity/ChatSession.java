package com.meng.mengchatservice.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 在线咨询会话表实体
 */
@Data
@TableName("chat_session")
public class ChatSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String userName;

    private Long targetId;

    private String targetName;

    private Long houseId;

    private String houseTitle;

    private String lastMessage;

    private LocalDateTime lastTime;

    private Integer unreadUser;

    private Integer unreadTarget;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
