package com.meng.mengchatapi.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 咨询会话 VO
 */
@Data
public class ChatSessionVO {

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

    /**
     * 对方当前是否在线（实时查询 WebSocket 会话表）
     */
    private Boolean targetOnline;
}
