package com.meng.mengaiservice.agent.service;

import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** 按登录租客或访客来源地址限流。 */
@Component
public class ChatRateLimiter {

    private static final DefaultRedisScript<Long> LIMIT = new DefaultRedisScript<>("""
            redis.call('ZREMRANGEBYSCORE',KEYS[1],'-inf',tonumber(ARGV[1])-60000)
            if redis.call('ZCARD',KEYS[1]) >= 15 then return 0 end
            redis.call('ZADD',KEYS[1],ARGV[1],ARGV[2])
            redis.call('EXPIRE',KEYS[1],60)
            return 1
            """, Long.class);

    @Resource
    private StringRedisTemplate redis;

    /** 过去 60 秒已受理 15 次时拒绝本次调用。 */
    public void check(Long user, String ip) {
        String key = "ai:ratelimit:" + (user > 0 ? user : ip);
        if (!Long.valueOf(1).equals(redis.execute(LIMIT, List.of(key),
                String.valueOf(System.currentTimeMillis()), UUID.randomUUID().toString()))) {
            throw new ServiceException("提问过于频繁，请稍后再试", ResultCode.REQUEST_FREQUENT.getCode());
        }
    }
}
