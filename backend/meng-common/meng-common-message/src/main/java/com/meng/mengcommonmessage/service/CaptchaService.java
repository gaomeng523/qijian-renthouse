package com.meng.mengcommonmessage.service;

import com.meng.mengcommoncore.utils.VerifyUtil;
import com.meng.mengcommondomain.constants.MessageConstants;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;

/**
 * 验证码服务
 */
@Service
@RefreshScope
public class CaptchaService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private Environment environment;

    @Autowired
    private AliSmsService aliSmsService;

    /**
     * 单个手机号，每日发送短信次数的限制
     */
    @Value("${sms.send-limit:10}")
    private Integer sendLimit;

    /**
     * 验证码的有效期，单位是分钟
     */
    @Value("${sms.code-expiration:5}")
    private Long phoneCodeExpiration;

    @Value("${sms.send-message:false}")
    private boolean sendMessage;

    /**
     * 仅开发、测试环境允许使用模拟验证码的手机号
     */
    @Value("${sms.mock-phones:}")
    private String mockPhones;

    /**
     * 同时校验发送间隔和当天的发送次数，避免并发重复发送
     */
    private static final DefaultRedisScript<Long> SEND_SCRIPT = new DefaultRedisScript<>("""
            local seconds = redis.call('ttl', KEYS[1])
            if seconds >= 0 then return math.max(seconds, 1) end
            if tonumber(redis.call('get', KEYS[2]) or '0') >= tonumber(ARGV[1]) then return -1 end
            redis.call('setex', KEYS[1], 60, '1')
            redis.call('incr', KEYS[2])
            redis.call('expire', KEYS[2], ARGV[2])
            redis.call('del', KEYS[3])
            return 0
            """, Long.class);

    /**
     * 验证码和错误次数共用有效期
     */
    private static final DefaultRedisScript<Long> SAVE_SCRIPT = new DefaultRedisScript<>("""
            redis.call('hset', KEYS[1], 'code', ARGV[1])
            return redis.call('expire', KEYS[1], ARGV[2])
            """, Long.class);

    /**
     * 原子校验验证码，验证通过或错误次数达到上限时立即删除
     */
    private static final DefaultRedisScript<Long> CHECK_SCRIPT = new DefaultRedisScript<>("""
            local code = redis.call('hget', KEYS[1], 'code')
            if not code then return 0 end
            if code == ARGV[1] then return redis.call('del', KEYS[1]) end
            if redis.call('hincrby', KEYS[1], 'errors', 1) >= tonumber(ARGV[2]) then
                redis.call('del', KEYS[1])
                return -2
            end
            return -1
            """, Long.class);

    /**
     * 发送验证码
     * @param phone 手机号
     */
    public void sendCode(String phone) {
        // 1 校验当前环境是否允许发送
        String key = getCodeKey(phone);
        // 2 限制发送间隔和当天的发送次数
        LocalDateTime now = LocalDateTime.now();
        long seconds = ChronoUnit.SECONDS.between(now, now.toLocalDate().plusDays(1).atStartOfDay()) + 1;
        Long result = stringRedisTemplate.execute(SEND_SCRIPT, Arrays.asList(
                MessageConstants.SMS_INTERVAL_KEY + phone, MessageConstants.SMS_CODE_TIMES_KEY + phone, key),
                String.valueOf(Math.min(sendLimit, 10)), String.valueOf(seconds));
        if (result == null) {
            throw new ServiceException(ResultCode.SEND_MSG_FAILED);
        }
        if (result < 0) {
            throw new ServiceException(ResultCode.SMS_DAILY_LIMIT);
        }
        if (result > 0) {
            throw new ServiceException("操作频繁，请在" + result + "秒之后再试", ResultCode.SMS_SEND_FREQUENT.getCode());
        }
        // 3 生成并发送验证码
        String code = sendMessage ? VerifyUtil.generateVerifyCode(MessageConstants.DEFAULT_SMS_LENGTH) : MessageConstants.DEFAULT_SMS_CODE;
        if (sendMessage && !aliSmsService.sendMobileCode(phone, code)) {
            throw new ServiceException(ResultCode.SEND_MSG_FAILED);
        }
        // 4 缓存验证码
        Long saved = stringRedisTemplate.execute(SAVE_SCRIPT, Collections.singletonList(key),
                code, String.valueOf(phoneCodeExpiration * 60));
        if (!Long.valueOf(1).equals(saved)) {
            throw new ServiceException(ResultCode.SEND_MSG_FAILED);
        }
    }

    /**
     * 校验并删除验证码
     * @param phone 手机号
     * @param code 验证码
     */
    public void checkCode(String phone, String code) {
        String key = getCodeKey(phone);
        Long result = stringRedisTemplate.execute(CHECK_SCRIPT, Collections.singletonList(key),
                code, String.valueOf(MessageConstants.SMS_ERROR_LIMIT));
        if (Long.valueOf(-2).equals(result)) {
            throw new ServiceException(ResultCode.SMS_VERIFY_OVERLIMIT);
        }
        if (Long.valueOf(-1).equals(result)) {
            throw new ServiceException(ResultCode.ERROR_CODE);
        }
        if (!Long.valueOf(1).equals(result)) {
            throw new ServiceException(ResultCode.INVALID_CODE);
        }
    }

    /**
     * 隔离线上和测试验证码，关闭短信时默认拒绝登录
     * @param phone 手机号
     * @return 验证码缓存key
     */
    private String getCodeKey(String phone) {
        if (!VerifyUtil.checkPhone(phone)) {
            throw new ServiceException(ResultCode.ERROR_PHONE_FORMAT);
        }
        if (sendMessage) {
            return MessageConstants.SMS_CODE_KEY + "online:" + phone;
        }
        String[] profiles = environment.getActiveProfiles();
        if (profiles.length != 1 || !("dev".equals(profiles[0]) || "test".equals(profiles[0]))
                || !Arrays.asList(mockPhones.split(",")).contains(phone)) {
            throw new ServiceException(ResultCode.SMS_LOGIN_DISABLED);
        }
        return MessageConstants.SMS_CODE_KEY + "mock:" + phone;
    }
}
