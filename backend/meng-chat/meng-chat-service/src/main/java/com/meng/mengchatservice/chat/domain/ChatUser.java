package com.meng.mengchatservice.chat.domain;

import com.meng.mengchatservice.chat.domain.entity.ChatSession;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;

/**
 * 租客和接待账号使用不同的用户表，编号可以相同
 */
public record ChatUser(Long id, String from) {

    public ChatUser {
        if (id == null || (!"app".equals(from) && !"sys".equals(from))) {
            throw new ServiceException("无效的聊天身份", ResultCode.ACCESS_DENIED.getCode());
        }
    }

    public static ChatUser of(LoginUserDTO user) {
        if (user == null) {
            throw new ServiceException("请先登录", ResultCode.TOKEN_EMPTY.getCode());
        }
        return new ChatUser(user.getUserId(), user.getUserFrom());
    }

    public boolean isTenant() {
        return "app".equals(from);
    }

    public String peerFrom() {
        return isTenant() ? "sys" : "app";
    }

    public String key() {
        return from + ":" + id;
    }

    public ChatUser peer(ChatSession session) {
        if (session == null || !id.equals(isTenant() ? session.getUserId() : session.getTargetId())) {
            throw new ServiceException("用户不属于当前会话", ResultCode.ACCESS_DENIED.getCode());
        }
        return new ChatUser(isTenant() ? session.getTargetId() : session.getUserId(), peerFrom());
    }
}
