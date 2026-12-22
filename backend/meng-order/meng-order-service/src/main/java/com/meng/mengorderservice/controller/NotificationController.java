package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.mengorderservice.domain.entity.UserNotification;
import com.meng.mengorderservice.mapper.UserNotificationMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 站内消息通知控制器
 */
@Slf4j
@RestController
@RequestMapping("/notification")
public class NotificationController {

    @Resource
    private UserNotificationMapper notificationMapper;

    @Resource
    private RedisService redisService;

    /**
     * 查询用户站内通知列表
     */
    @GetMapping("/list")
    public R<List<UserNotification>> list(
            @RequestParam("userId") Long userId,
            @RequestParam(value = "isRead", required = false) Integer isRead) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId);
        if (isRead != null) {
            wrapper.eq(UserNotification::getIsRead, isRead);
        }
        wrapper.orderByDesc(UserNotification::getCreateTime);
        return R.ok(notificationMapper.selectList(wrapper));
    }

    /**
     * 获取未读通知数（带 Redis 缓存）
     */
    @GetMapping("/unread_count")
    public R<Long> unreadCount(@RequestParam("userId") Long userId) {
        String key = NotificationHelper.CACHE_UNREAD_PREFIX + userId;
        try {
            Long cached = redisService.getCacheObject(key, new TypeReference<Long>() {});
            if (cached != null) {
                return R.ok(cached);
            }
        } catch (Exception e) {
            log.warn("读取通知未读数缓存失败 userId={}: {}", userId, e.getMessage());
        }
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0));
        try {
            redisService.setCacheObject(key, count, 30L, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入通知未读数缓存失败 userId={}: {}", userId, e.getMessage());
        }
        return R.ok(count);
    }

    /**
     * 标记单条通知已读
     */
    @PostMapping("/read")
    public R<Boolean> markRead(@RequestParam("id") Long id, @RequestParam("userId") Long userId) {
        boolean updated = notificationMapper.update(null, new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getId, id)
                .eq(UserNotification::getUserId, userId)
                .set(UserNotification::getIsRead, 1)) > 0;
        redisService.deleteObject(NotificationHelper.CACHE_UNREAD_PREFIX + userId);
        return R.ok(updated);
    }

    /**
     * 一键全部已读
     */
    @PostMapping("/read_all")
    public R<Boolean> readAll(@RequestParam("userId") Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0)
                .set(UserNotification::getIsRead, 1));
        redisService.deleteObject(NotificationHelper.CACHE_UNREAD_PREFIX + userId);
        return R.ok(true);
    }
}
