package com.meng.mengchatservice.chat.controller;

import com.meng.mengchatapi.domain.dto.ChatSendMsgReqDTO;
import com.meng.mengchatapi.domain.dto.ChatSessionCreateReqDTO;
import com.meng.mengchatapi.domain.vo.ChatMessageVO;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.service.IChatService;
import com.meng.mengchatservice.websocket.ChatSessionManager;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * 在线咨询 REST 接口（与 WebSocket 配合使用：会话列表、历史记录、已读、在线状态、HTTP 备用发消息）
 */
@RestController
public class ChatController {

    @Resource
    private IChatService chatService;

    @Resource
    private ChatSessionManager sessionManager;

    @Resource
    private TokenService tokenService;

    private ChatUser currentUser(Long userId) {
        ChatUser user = ChatUser.of(tokenService.getLoginUser());
        if (!user.id().equals(userId)) {
            throw new ServiceException("聊天账号与登录用户不匹配", ResultCode.ACCESS_DENIED.getCode());
        }
        return user;
    }

    /**
     * 创建或获取咨询会话
     */
    @PostMapping("/session/create")
    public R<ChatSessionVO> createSession(@RequestBody @Validated ChatSessionCreateReqDTO reqDTO) {
        if (!currentUser(reqDTO.getUserId()).isTenant()) {
            throw new ServiceException("请使用租客账号发起咨询", ResultCode.ACCESS_DENIED.getCode());
        }
        return R.ok(chatService.createOrGetSession(reqDTO));
    }

    /**
     * 获取用户的会话列表
     */
    @GetMapping("/session/list")
    public R<List<ChatSessionVO>> listSessions(@RequestParam("userId") Long userId) {
        return R.ok(chatService.listSessions(currentUser(userId)));
    }

    /**
     * 分页查询会话历史消息
     */
    @GetMapping("/message/history")
    public R<BasePageVO<ChatMessageVO>> listMessages(
            @RequestParam("sessionId") Long sessionId,
            @RequestParam(value = "pageNo", required = false, defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", required = false, defaultValue = "20") Integer pageSize) {
        return R.ok(chatService.listMessages(sessionId, pageNo, pageSize, ChatUser.of(tokenService.getLoginUser())));
    }

    /**
     * 标记会话消息已读
     */
    @PostMapping("/message/read")
    public R<Boolean> markAsRead(
            @RequestParam("sessionId") Long sessionId,
            @RequestParam("userId") Long userId,
            @RequestParam(value = "lastMessageId", required = false) Long lastMessageId) {
        return R.ok(chatService.markAsRead(sessionId, currentUser(userId), lastMessageId));
    }

    /**
     * 获取用户总未读消息数（Redis 缓存）
     */
    @GetMapping("/message/unread_count")
    public R<Long> unreadCount(@RequestParam("userId") Long userId) {
        return R.ok(chatService.getUnreadCount(currentUser(userId)));
    }

    /**
     * 兼容原有路径，按登录身份查询未读消息数
     */
    @GetMapping("/nologin/unread_count")
    public R<Long> unreadCountNoLogin(@RequestParam("userId") Long userId) {
        return R.ok(chatService.getUnreadCount(currentUser(userId)));
    }

    /**
     * HTTP 备用发送消息（落库 + 若对方 WebSocket 在线则实时推送）
     */
    @PostMapping({"/message/send", "/nologin/send"})
    public R<ChatMessageVO> send(@RequestBody @Validated ChatSendMsgReqDTO reqDTO) {
        return R.ok(chatService.sendMessageAndPush(reqDTO, currentUser(reqDTO.getSenderId())));
    }

    /**
     * 查询某用户当前是否在线
     */
    @GetMapping("/nologin/online")
    public R<Boolean> isOnline(@RequestParam("userId") Long userId,
                               @RequestParam(value = "userFrom", defaultValue = "app") String userFrom) {
        return R.ok(sessionManager.isOnline(new ChatUser(userId, userFrom).key()));
    }

    /**
     * 获取当前在线用户 ID 列表
     */
    @GetMapping("/nologin/online_users")
    public R<Set<Long>> onlineUsers(@RequestParam(value = "userFrom", defaultValue = "app") String userFrom) {
        return R.ok(sessionManager.getOnlineUserIds(userFrom));
    }
}
