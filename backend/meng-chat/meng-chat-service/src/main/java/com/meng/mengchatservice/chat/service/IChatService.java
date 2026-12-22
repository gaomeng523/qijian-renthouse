package com.meng.mengchatservice.chat.service;

import com.meng.mengchatapi.domain.dto.ChatSendMsgReqDTO;
import com.meng.mengchatapi.domain.dto.ChatSessionCreateReqDTO;
import com.meng.mengchatapi.domain.vo.ChatMessageVO;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengcommondomain.domain.vo.BasePageVO;

import java.util.List;

/**
 * 在线咨询业务服务接口
 */
public interface IChatService {

    /**
     * 创建或获取会话
     */
    ChatSessionVO createOrGetSession(ChatSessionCreateReqDTO reqDTO);

    /**
     * 查询某用户的全部会话列表
     */
    List<ChatSessionVO> listSessions(ChatUser user);

    /**
     * 分页查询会话历史消息
     */
    BasePageVO<ChatMessageVO> listMessages(Long sessionId, Integer pageNo, Integer pageSize, ChatUser user);

    /**
     * 标记会话消息已读
     */
    Boolean markAsRead(Long sessionId, ChatUser user, Long lastMessageId);

    /**
     * 获取用户总未读消息数（带 Redis 缓存）
     */
    Long getUnreadCount(ChatUser user);

    /**
     * 保存消息并通过 WebSocket 实时推送给接收方
     */
    ChatMessageVO sendMessageAndPush(ChatSendMsgReqDTO reqDTO, ChatUser sender);
}
