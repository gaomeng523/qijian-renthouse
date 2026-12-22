package com.meng.mengchatservice.websocket;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 在线会话管理器（本地内存连接表 + Redis 在线集合，支持多端/多节点）
 */
@Slf4j
@Component
public class ChatSessionManager {

    private static final String REDIS_ONLINE_USERS_KEY = "chat:online:users:v2";

    private final ConcurrentHashMap<String, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public void addSession(String userKey, WebSocketSession session) {
        userSessions.computeIfAbsent(userKey, k -> ConcurrentHashMap.newKeySet()).add(session);
        try {
            stringRedisTemplate.opsForSet().add(REDIS_ONLINE_USERS_KEY, userKey);
        } catch (Exception e) {
            log.warn("[WebSocket] 同步 Redis 在线状态失败 userKey={}: {}", userKey, e.getMessage());
        }
        log.info("[WebSocket] 用户上线 userKey={}, sessionId={}, 当前连接数={}",
                userKey, session.getId(), userSessions.get(userKey).size());
    }

    public void removeSession(String userKey, WebSocketSession session) {
        if (userKey == null) {
            return;
        }
        Set<WebSocketSession> sessions = userSessions.get(userKey);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                userSessions.remove(userKey);
                try {
                    stringRedisTemplate.opsForSet().remove(REDIS_ONLINE_USERS_KEY, userKey);
                } catch (Exception e) {
                    log.warn("[WebSocket] 移除 Redis 在线状态失败 userKey={}: {}", userKey, e.getMessage());
                }
            }
        }
        log.info("[WebSocket] 用户下线 userKey={}, sessionId={}", userKey, session.getId());
    }

    public boolean isOnlineLocal(String userKey) {
        if (userKey == null) {
            return false;
        }
        Set<WebSocketSession> sessions = userSessions.get(userKey);
        return sessions != null && sessions.stream().anyMatch(WebSocketSession::isOpen);
    }

    public boolean isOnline(String userKey) {
        if (isOnlineLocal(userKey)) {
            return true;
        }
        if (userKey == null) {
            return false;
        }
        try {
            Boolean member = stringRedisTemplate.opsForSet().isMember(REDIS_ONLINE_USERS_KEY, userKey);
            return Boolean.TRUE.equals(member);
        } catch (Exception e) {
            return false;
        }
    }

    public Set<Long> getOnlineUserIds(String userFrom) {
        Set<String> keys = new LinkedHashSet<>(userSessions.keySet());
        try {
            Set<String> members = stringRedisTemplate.opsForSet().members(REDIS_ONLINE_USERS_KEY);
            if (members != null) {
                keys.addAll(members);
            }
        } catch (Exception e) {
            log.warn("[WebSocket] 读取 Redis 在线用户列表失败: {}", e.getMessage());
        }
        Set<Long> result = new LinkedHashSet<>();
        String prefix = userFrom + ":";
        for (String key : keys) {
            if (key.startsWith(prefix)) {
                try {
                    result.add(Long.parseLong(key.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    /**
     * 向指定用户的所有在线连接推送文本消息
     *
     * @return 是否至少推送成功一个连接
     */
    public boolean sendToUser(String userKey, String payload) {
        Set<WebSocketSession> sessions = userSessions.get(userKey);
        if (sessions == null || sessions.isEmpty()) {
            return false;
        }
        boolean delivered = false;
        TextMessage message = new TextMessage(payload);
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                try {
                    synchronized (session) {
                        session.sendMessage(message);
                    }
                    delivered = true;
                } catch (IOException e) {
                    log.warn("[WebSocket] 推送消息失败 userKey={}, sessionId={}, err={}",
                            userKey, session.getId(), e.getMessage());
                }
            }
        }
        return delivered;
    }

    public void sendToSession(WebSocketSession session, String payload) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(payload));
            }
        } catch (IOException e) {
            log.warn("[WebSocket] 单连接回复失败 sessionId={}, err={}", session.getId(), e.getMessage());
        }
    }
}
