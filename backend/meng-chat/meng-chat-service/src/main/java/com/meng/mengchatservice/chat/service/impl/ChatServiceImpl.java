package com.meng.mengchatservice.chat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengchatapi.domain.dto.ChatSendMsgReqDTO;
import com.meng.mengchatapi.domain.dto.ChatSessionCreateReqDTO;
import com.meng.mengchatapi.domain.vo.ChatMessageVO;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.domain.entity.ChatMessage;
import com.meng.mengchatservice.chat.domain.entity.ChatSession;
import com.meng.mengchatservice.chat.mapper.ChatMessageMapper;
import com.meng.mengchatservice.chat.mapper.ChatSessionMapper;
import com.meng.mengchatservice.chat.service.IChatService;
import com.meng.mengchatservice.websocket.ChatRedisConfig;
import com.meng.mengchatservice.websocket.ChatSessionManager;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 在线咨询业务服务实现类
 */
@Slf4j
@Service
public class ChatServiceImpl implements IChatService {

    private static final String CACHE_UNREAD_PREFIX = "chat:unread:";
    private static final String CACHE_HISTORY_PREFIX = "chat:history:v2:";
    private static final long CACHE_TTL_MINUTES = 30L;

    @Resource
    private ChatSessionMapper chatSessionMapper;

    @Resource
    private ChatMessageMapper chatMessageMapper;

    @Resource
    private ChatSessionManager sessionManager;

    @Resource
    private HouseFeignClient houseFeignClient;

    @Resource
    private RedisService redisService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatSessionVO createOrGetSession(ChatSessionCreateReqDTO reqDTO) {
        LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatSession::getUserId, reqDTO.getUserId())
                .eq(ChatSession::getTargetId, reqDTO.getTargetId());
        if (reqDTO.getHouseId() != null) {
            wrapper.eq(ChatSession::getHouseId, reqDTO.getHouseId());
        } else {
            wrapper.isNull(ChatSession::getHouseId);
        }

        ChatSession session = chatSessionMapper.selectOne(wrapper);
        if (session == null) {
            session = new ChatSession();
            session.setUserId(reqDTO.getUserId());
            session.setUserName(StringUtils.defaultString(reqDTO.getUserName()));
            session.setTargetId(reqDTO.getTargetId());
            session.setTargetName(StringUtils.defaultString(reqDTO.getTargetName()));
            session.setHouseId(reqDTO.getHouseId());
            session.setHouseTitle(resolveHouseTitle(reqDTO.getHouseId(), reqDTO.getHouseTitle()));
            session.setLastMessage("");
            session.setLastTime(LocalDateTime.now());
            session.setUnreadUser(0);
            session.setUnreadTarget(0);
            chatSessionMapper.insert(session);
        }
        return toSessionVO(session, new ChatUser(reqDTO.getUserId(), "app"));
    }

    @Override
    public List<ChatSessionVO> listSessions(ChatUser user) {
        List<ChatSession> sessions = chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(user.isTenant(), ChatSession::getUserId, user.id())
                        .eq(!user.isTenant(), ChatSession::getTargetId, user.id())
                        .orderByDesc(ChatSession::getLastTime)
                        .orderByDesc(ChatSession::getId)
        );
        List<ChatSessionVO> result = new ArrayList<>();
        for (ChatSession session : sessions) {
            result.add(toSessionVO(session, user));
        }
        return result;
    }

    @Override
    public BasePageVO<ChatMessageVO> listMessages(Long sessionId, Integer pageNo, Integer pageSize, ChatUser user) {
        user.peer(chatSessionMapper.selectById(sessionId));
        int current = (pageNo == null || pageNo < 1) ? 1 : pageNo;
        int size = (pageSize == null || pageSize < 1) ? 20 : Math.min(pageSize, 100);

        // 首页最近消息（默认 20 条）走 Redis 缓存
        boolean useCache = (current == 1 && size == 20);
        String historyKey = CACHE_HISTORY_PREFIX + sessionId;
        if (useCache) {
            try {
                BasePageVO<ChatMessageVO> cached = redisService.getCacheObject(
                        historyKey, new TypeReference<BasePageVO<ChatMessageVO>>() {});
                if (cached != null) {
                    return cached;
                }
            } catch (Exception e) {
                log.warn("[Chat缓存] 读取最近消息缓存失败 sessionId={}, 回源DB: {}", sessionId, e.getMessage());
            }
        }

        Page<ChatMessage> page = chatMessageMapper.selectPage(
                new Page<>(current, size),
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByDesc(ChatMessage::getId)
        );

        BasePageVO<ChatMessageVO> result = new BasePageVO<>();
        result.setTotals(((Long) page.getTotal()).intValue());
        result.setTotalPages(((Long) page.getPages()).intValue());

        List<ChatMessageVO> list = new ArrayList<>();
        for (ChatMessage msg : page.getRecords()) {
            ChatMessageVO vo = new ChatMessageVO();
            BeanUtils.copyProperties(msg, vo);
            list.add(vo);
        }
        // 倒序分页查出最新消息后反转为正序方便前端渲染聊天流
        Collections.reverse(list);
        result.setList(list);

        if (useCache) {
            try {
                redisService.setCacheObject(historyKey, result, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("[Chat缓存] 写入最近消息缓存失败 sessionId={}: {}", sessionId, e.getMessage());
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean markAsRead(Long sessionId, ChatUser user, Long lastMessageId) {
        ChatSession session = chatSessionMapper.selectForUpdate(sessionId);
        if (session == null) {
            throw new ServiceException("会话不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        user.peer(session);

        // 只标记客户端已展示的消息，保留查询后新到达的未读消息
        chatMessageMapper.update(null, new LambdaUpdateWrapper<ChatMessage>()
                .le(lastMessageId != null, ChatMessage::getId, lastMessageId)
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getReceiverId, user.id())
                .eq(ChatMessage::getSenderFrom, user.peerFrom())
                .eq(ChatMessage::getIsRead, 0)
                .set(ChatMessage::getIsRead, 1));

        Long unread = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getReceiverId, user.id())
                .eq(ChatMessage::getSenderFrom, user.peerFrom())
                .eq(ChatMessage::getIsRead, 0));
        if (user.isTenant()) {
            session.setUnreadUser(unread.intValue());
        } else {
            session.setUnreadTarget(unread.intValue());
        }
        if (chatSessionMapper.updateById(session) != 1) {
            throw new ServiceException("更新会话未读数失败");
        }
        afterMessageCommit(sessionId, user, null);
        return true;
    }

    @Override
    public Long getUnreadCount(ChatUser user) {
        String key = CACHE_UNREAD_PREFIX + user.key();
        try {
            Long cached = redisService.getCacheObject(key, new TypeReference<Long>() {});
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("[Chat缓存] 读取未读数缓存失败 user={}, 回源DB: {}", user.key(), e.getMessage());
        }

        Long count = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getReceiverId, user.id())
                .eq(ChatMessage::getSenderFrom, user.peerFrom())
                .eq(ChatMessage::getIsRead, 0));
        try {
            redisService.setCacheObject(key, count, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("[Chat缓存] 写入未读数缓存失败 user={}: {}", user.key(), e.getMessage());
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatMessageVO sendMessageAndPush(ChatSendMsgReqDTO reqDTO, ChatUser sender) {
        if (!sender.id().equals(reqDTO.getSenderId())) {
            throw new ServiceException("发送方与登录用户不匹配", ResultCode.ACCESS_DENIED.getCode());
        }
        ChatSession session = resolveSessionForSend(reqDTO, sender);
        ChatUser receiver = sender.peer(session);
        if (!receiver.id().equals(reqDTO.getReceiverId())) {
            throw new ServiceException("消息收发双方与会话不匹配", ResultCode.ACCESS_DENIED.getCode());
        }
        ChatMessage message = new ChatMessage();
        message.setSessionId(session.getId());
        message.setSenderId(sender.id());
        message.setSenderFrom(sender.from());
        message.setSenderName(StringUtils.defaultString(reqDTO.getSenderName()));
        message.setReceiverId(reqDTO.getReceiverId());
        message.setHouseId(reqDTO.getHouseId() != null ? reqDTO.getHouseId() : session.getHouseId());
        message.setMsgType(StringUtils.isNotBlank(reqDTO.getMsgType()) ? reqDTO.getMsgType().toUpperCase() : "TEXT");
        message.setContent(reqDTO.getContent());
        message.setIsRead(0);
        if (chatMessageMapper.insert(message) != 1) {
            throw new ServiceException("保存消息失败");
        }

        // 更新会话最新消息摘要与未读数
        String summary = "IMAGE".equals(message.getMsgType()) ? "[图片]"
                : "HOUSE_CARD".equals(message.getMsgType()) ? "[房源卡片]"
                : StringUtils.abbreviate(message.getContent(), 100);
        session.setLastMessage(summary);
        session.setLastTime(LocalDateTime.now());
        if (sender.isTenant()) {
            session.setUnreadTarget(session.getUnreadTarget() + 1);
        } else {
            session.setUnreadUser(session.getUnreadUser() + 1);
        }
        if (chatSessionMapper.updateById(session) != 1) {
            throw new ServiceException("更新会话失败");
        }

        ChatMessageVO vo = new ChatMessageVO();
        BeanUtils.copyProperties(message, vo);

        afterMessageCommit(session.getId(), receiver, vo);
        return vo;
    }

    /**
     * 消息事务提交后再清理缓存和推送，避免接收端读到旧消息
     */
    private void afterMessageCommit(Long sessionId, ChatUser receiver, ChatMessageVO message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                evictCache(sessionId, receiver);
                if (message != null) {
                    pushToReceiver(message, receiver);
                }
            }
        });
    }

    private ChatSession resolveSessionForSend(ChatSendMsgReqDTO reqDTO, ChatUser sender) {
        if (reqDTO.getSessionId() != null) {
            ChatSession existing = chatSessionMapper.selectForUpdate(reqDTO.getSessionId());
            if (existing == null) {
                throw new ServiceException("会话不存在", ResultCode.DATA_NOT_FOUND.getCode());
            }
            return existing;
        }
        // 始终将租客放在 user 一侧，接待人放在 target 一侧
        ChatSessionCreateReqDTO createDTO = new ChatSessionCreateReqDTO();
        createDTO.setUserId(sender.isTenant() ? sender.id() : reqDTO.getReceiverId());
        createDTO.setUserName(sender.isTenant() ? reqDTO.getSenderName() : reqDTO.getReceiverName());
        createDTO.setTargetId(sender.isTenant() ? reqDTO.getReceiverId() : sender.id());
        createDTO.setTargetName(sender.isTenant() ? reqDTO.getReceiverName() : reqDTO.getSenderName());
        createDTO.setHouseId(reqDTO.getHouseId());
        ChatSessionVO created = createOrGetSession(createDTO);
        return chatSessionMapper.selectForUpdate(created.getId());
    }

    private void pushToReceiver(ChatMessageVO vo, ChatUser receiver) {
        try {
            Map<String, Object> packet = new LinkedHashMap<>();
            packet.put("type", "CHAT");
            packet.put("data", vo);
            String json = objectMapper.writeValueAsString(packet);
            if (sessionManager.isOnlineLocal(receiver.key())) {
                boolean delivered = sessionManager.sendToUser(receiver.key(), json);
                log.info("[WebSocket] 本机消息推送 receiverId={}, sessionId={}, msgId={}, delivered={}",
                        vo.getReceiverId(), vo.getSessionId(), vo.getId(), delivered);
            } else {
                // 本机无连接时通过 Redis Pub/Sub 广播，支持多节点部署
                Map<String, Object> dispatch = new LinkedHashMap<>();
                dispatch.put("receiverKey", receiver.key());
                dispatch.put("payload", json);
                stringRedisTemplate.convertAndSend(ChatRedisConfig.WS_DISPATCH_CHANNEL,
                        objectMapper.writeValueAsString(dispatch));
                log.info("[Redis Pub/Sub] 跨节点广播消息 receiverId={}, sessionId={}, msgId={}",
                        vo.getReceiverId(), vo.getSessionId(), vo.getId());
            }
        } catch (Exception e) {
            log.warn("[WebSocket] 推送消息失败: {}", e.getMessage());
        }
    }

    private void evictCache(Long sessionId, ChatUser receiver) {
        try {
            if (sessionId != null) {
                redisService.deleteObject(CACHE_HISTORY_PREFIX + sessionId);
            }
            if (receiver != null) {
                redisService.deleteObject(CACHE_UNREAD_PREFIX + receiver.key());
            }
        } catch (Exception e) {
            log.warn("[Chat缓存] 清理缓存失败 sessionId={}, receiver={}: {}", sessionId, receiver.key(), e.getMessage());
        }
    }

    private String resolveHouseTitle(Long houseId, String houseTitle) {
        if (StringUtils.isNotBlank(houseTitle)) {
            return houseTitle;
        }
        if (houseId == null) {
            return "";
        }
        try {
            R<HouseInfoDTO> resp = houseFeignClient.getHouseInfo(houseId);
            if (resp != null && resp.getData() != null && StringUtils.isNotBlank(resp.getData().getTitle())) {
                return resp.getData().getTitle();
            }
        } catch (Exception e) {
            log.warn("调用 meng-house 获取房源标题失败, houseId={}: {}", houseId, e.getMessage());
        }
        return "";
    }

    private ChatSessionVO toSessionVO(ChatSession session, ChatUser user) {
        ChatSessionVO vo = new ChatSessionVO();
        BeanUtils.copyProperties(session, vo);
        vo.setTargetOnline(sessionManager.isOnline(user.peer(session).key()));
        return vo;
    }
}
