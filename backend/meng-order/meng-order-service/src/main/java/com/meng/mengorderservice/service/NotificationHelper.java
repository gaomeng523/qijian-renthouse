package com.meng.mengorderservice.service;

import com.meng.mengcommonredis.service.RedisService;
import com.meng.mengorderservice.domain.entity.UserNotification;
import com.meng.mengorderservice.mapper.UserNotificationMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 站内消息通知写入助手（自动维护 Redis 未读数缓存）
 */
@Slf4j
@Component
public class NotificationHelper {

    public static final String CACHE_UNREAD_PREFIX = "notify:unread:";

    @Resource
    private UserNotificationMapper notificationMapper;

    @Resource
    private RedisService redisService;

    public void send(Long userId, String bizType, Long bizId, String title, String content) {
        if (userId == null) {
            return;
        }
        try {
            UserNotification n = new UserNotification();
            n.setUserId(userId);
            n.setBizType(bizType);
            n.setBizId(bizId);
            n.setTitle(title);
            n.setContent(content);
            n.setIsRead(0);
            notificationMapper.insert(n);
            redisService.deleteObject(CACHE_UNREAD_PREFIX + userId);
        } catch (Exception e) {
            log.warn("发送站内通知失败 userId={}, title={}: {}", userId, title, e.getMessage());
        }
    }
}
