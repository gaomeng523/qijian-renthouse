package com.meng.mengaiservice.agent.confirm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.AppointmentDraftDTO;
import com.meng.mengaiservice.agent.domain.dto.ConfirmActionDTO;
import com.meng.mengaiservice.agent.mapper.AiSessionMapper;
import com.meng.mengaiservice.agent.service.IAiSessionService;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderapi.domain.dto.AgentAppointmentDTO;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 在生成预约意向和实际写单之间加入租客确认（Human-in-the-Loop）。
 * 工具只能签发短期草稿，租客主动确认后才由服务端取回原始房源与时间并提交订单。
 * Redis 保护的是令牌只消费一次，订单服务的远程写入不在脚本的原子范围内。
 */
@Slf4j
@Component
public class ActionConfirmManager {

    private static final String PREFIX = "ai:confirm:";
    public static final int TTL_SECONDS = 600;
    // 1. 兼容 Redis 3.0，用 Lua 将 HMSET 和 EXPIRE 放在一次执行中，避免客户端分两次请求时中断而留下无期限草稿。
    private static final DefaultRedisScript<Long> ISSUE = new DefaultRedisScript<>("""
            redis.call('HMSET',KEYS[1],'userId',ARGV[1],'draft',ARGV[2])
            return redis.call('EXPIRE',KEYS[1],ARGV[3])
            """, Long.class);
    // 2. KEYS[1] 是令牌键，ARGV[1] 是当前租客编号。Lua 的 ~= 表示不等，失配或过期直接返回 nil，不删除他人草稿。
    // 校验、读取和 DEL 期间其他请求不能插入。并发点击只有一次能取到草稿，无需新版 GETDEL 命令。
    private static final DefaultRedisScript<String> CONSUME = new DefaultRedisScript<>("""
            if redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then return nil end
            local draft = redis.call('HGET', KEYS[1], 'draft')
            redis.call('DEL', KEYS[1])
            return draft
            """, String.class);

    @Resource
    private ObjectMapper json;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private OrderAgentFeignClient orders;

    @Resource
    private AiSessionMapper mapper;

    @Resource
    private IAiSessionService sessions;

    /** 设置十分钟过期时间，草稿内容不由前端回传。 */
    public String issue(AppointmentDraftDTO draft) {
        String token = "cf_" + UUID.randomUUID();
        try {
            redis.execute(ISSUE, List.of(PREFIX + token), draft.getUserId().toString(),
                    json.writeValueAsString(draft), String.valueOf(TTL_SECONDS));
            return token;
        } catch (JsonProcessingException e) {
            throw new ServiceException("无法生成预约草稿");
        }
    }

    /** 比较完整字符串编号，跨租客请求不能消耗他人令牌。 */
    AppointmentDraftDTO consume(String token, Long user) {
        // 按字符串比较完整的 Long 编号，避免 Lua 转成浮点数后丢失大整数低位。
        String value = redis.execute(CONSUME, List.of(PREFIX + token), user.toString());
        if (value == null) {
            throw new ServiceException("确认已失效或不属于当前租客，请重新发起", ResultCode.DATA_CONFLICT.getCode());
        }
        try {
            AppointmentDraftDTO draft = json.readValue(value, AppointmentDraftDTO.class);
            if (!user.equals(draft.getUserId())) {
                throw new ServiceException(ResultCode.ACCESS_DENIED);
            }
            return draft;
        } catch (JsonProcessingException e) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
    }

    /** 单次消费后仅允许修改联系电话和备注，不重试具有副作用的远程调用。 */
    public Map<String, Object> confirm(ConfirmActionDTO req, TenantContext tenant) {
        // 1. 同时核对令牌、租客身份和会话归属
        Long user = tenant.requireUser();
        AppointmentDraftDTO draft = consume(req.getConfirmToken(), user);
        sessions.owned(draft.getSessionId(), user);
        AgentAppointmentDTO order = new AgentAppointmentDTO();
        BeanUtils.copyProperties(draft, order);
        order.setUserPhone(StringUtils.defaultIfBlank(req.getUserPhone(), draft.getUserPhone()));
        if (req.getRemark() != null) {
            order.setRemark(req.getRemark());
        }
        // 2. 由订单服务在事务内再次校验房态与时间
        // 令牌此时已消费。远端超时也可能已经成单，不能自动重试或重新放回令牌。
        var response = orders.createAppointment(tenant.getAuthorization(), order);
        if (response == null || response.getCode() != ResultCode.SUCCESS.getCode() || response.getData() == null) {
            throw new ServiceException("预约未确认，请查看我的预约");
        }
        Long id = response.getData();
        // 3. 成单后即使历史更新异常也返回实际单号
        try {
            if (mapper.submitted(user, draft.getSessionId(), draft.getMessageId(), req.getConfirmToken(), id) != 1) {
                log.warn("确认卡未更新 appointmentId={}", id);
            }
            redis.delete("ai:mem:" + draft.getSessionId());
        } catch (RuntimeException e) {
            log.warn("预约已提交，历史状态同步异常 appointmentId={}", id);
        }
        return Map.of("appointmentId", id, "status", "SUBMITTED", "appointmentStatus", "PENDING");
    }
}
