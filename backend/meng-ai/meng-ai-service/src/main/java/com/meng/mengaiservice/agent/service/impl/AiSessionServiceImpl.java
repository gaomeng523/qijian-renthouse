package com.meng.mengaiservice.agent.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.*;
import com.meng.mengaiservice.agent.domain.vo.*;
import com.meng.mengaiservice.agent.mapper.AiSessionMapper;
import com.meng.mengaiservice.agent.service.IAiSessionService;
import com.meng.mengaiservice.agent.service.GuideRules;
import com.meng.mengaiservice.agent.service.LocalGuide;
import com.meng.mengchatapi.domain.dto.ChatHandoffDTO;
import com.meng.mengchatapi.feign.ChatHandoffFeignClient;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 数据库维护会话归属，Redis 只保存短期对话窗口。 */
@Slf4j
@Service
public class AiSessionServiceImpl implements IAiSessionService {

    private static final String MEMORY = "ai:mem:";
    private static final DefaultRedisScript<Long> REFRESH = new DefaultRedisScript<>("""
            redis.call('DEL', KEYS[1])
            for i=1,#ARGV do redis.call('RPUSH', KEYS[1], ARGV[i]) end
            return redis.call('EXPIRE', KEYS[1],86400)
            """, Long.class);

    @Resource
    private AiSessionMapper mapper;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private ObjectMapper json;

    @Resource
    private ChatHandoffFeignClient chat;

    @Resource
    private LocalGuide local;

    /** 在短事务内完成会话创建与双方消息编号分配。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO begin(ChatStreamDTO req, Long user, String traceId) {
        // 1. 同一会话固定场景，禁止跨用户续聊
        if (req.getSessionId() == null) {
            SessionVO session = new SessionVO();
            session.setUserId(user);
            session.setTitle(StringUtils.left(req.getMessage(), 48));
            session.setScene(req.getScene());
            session.setContextHouseId(req.getContextHouseId());
            mapper.create(session);
            req.setSessionId(session.getId());
        } else {
            SessionVO session = owned(req.getSessionId(), user);
            if (!session.getScene().equals(req.getScene())) {
                throw new ServiceException("请新建对应场景会话", ResultCode.INVALID_PARA.getCode());
            }
            if (req.getContextHouseId() == null) {
                req.setContextHouseId(session.getContextHouseId());
            }
        }
        // 2. 预留助手消息编号，确认卡可以立即关联
        MessageVO msg = new MessageVO();
        msg.setSessionId(req.getSessionId());
        msg.setTraceId(traceId);
        msg.setRole("USER");
        msg.setContent(req.getMessage());
        mapper.append(msg);
        msg.setId(null);
        msg.setRole("ASSISTANT");
        msg.setContent("");
        mapper.append(msg);
        return msg;
    }

    /** 校验会话未删除且属于本人。 */
    @Override
    public SessionVO owned(Long id, Long user) {
        SessionVO session = mapper.owned(id, user);
        if (session == null || !user.equals(session.getUserId()) || user <= 0) {
            throw new ServiceException(ResultCode.ACCESS_DENIED);
        }
        return session;
    }

    /** 最近活跃会话优先。 */
    @Override
    public List<SessionVO> list(Long user) {
        return mapper.list(user);
    }

    /** 历史始终回源数据库，确保卡片状态最新。 */
    @Override
    public List<MessageVO> messages(Long id, Long user) {
        owned(id, user);
        List<MessageVO> rows = mapper.messages(id, user);
        for (MessageVO msg : rows) {
            if (msg.getCardsJson() == null || !msg.getCardsJson().contains("action_confirm")) {
                continue;
            }
            try {
                var root = json.readTree(msg.getCardsJson());
                if (root.path("action_confirm") instanceof com.fasterxml.jackson.databind.node.ObjectNode action
                        && "WAIT_CONFIRM".equals(action.path("status").asText())
                        && action.path("expiresAt").asLong() <= System.currentTimeMillis()) {
                    action.put("status", "EXPIRED");
                    action.remove("confirmToken");
                    msg.setCardsJson(json.writeValueAsString(root));
                }
            } catch (java.io.IOException e) {
                log.warn("历史卡片解析失败 messageId={}", msg.getId());
            }
        }
        return rows;
    }

    /** 验证归属后读取记忆，缺失时回源数据库。 */
    @Override
    public List<MessageVO> recent(Long id, Long user) {
        if (id == null) {
            return List.of();
        }
        owned(id, user);
        try {
            List<String> values = redis.opsForList().range(MEMORY + id, -12, -1);
            if (values != null && !values.isEmpty()) {
                List<MessageVO> history = new ArrayList<>();
                for (String value : values) {
                    history.add(json.readValue(value, MessageVO.class));
                }
                return history;
            }
        } catch (Exception e) {
            log.warn("会话记忆读取失败 sessionId={}", id);
        }
        return window(id, user);
    }

    private List<MessageVO> window(Long id, Long user) {
        List<MessageVO> rows = new ArrayList<>(mapper.recent(id, user));
        Collections.reverse(rows);
        return rows;
    }

    /** 写回消息，并在完成后一次性替换最近 12 条记忆。 */
    @Override
    public void save(MessageVO msg, Long user, boolean complete) {
        if (mapper.finish(msg, user) == 0) {
            owned(msg.getSessionId(), user);
        }
        if (!complete) {
            return;
        }
        try {
            List<String> values = new ArrayList<>();
            for (MessageVO row : window(msg.getSessionId(), user)) {
                values.add(json.writeValueAsString(row));
            }
            redis.execute(REFRESH, List.of(MEMORY + msg.getSessionId()), values.toArray());
        } catch (Exception e) {
            log.warn("会话记忆刷新失败 sessionId={}", msg.getSessionId());
        }
    }

    /** 删除后禁止使用残留记忆。 */
    @Override
    public void delete(Long id, Long user) {
        if (mapper.delete(id, user) != 1) {
            throw new ServiceException(ResultCode.ACCESS_DENIED);
        }
        redis.delete(MEMORY + id);
    }

    /** 仅转接导购诉求，不向人工服务传递合同内容或完整历史。 */
    @Override
    public Map<String, Object> handoff(HandoffDTO req, TenantContext tenant) {
        // 1. 提取近期租客问题，保留首轮预算和末轮需求
        Long user = tenant.requireUser();
        SessionVO session = owned(req.getSessionId(), user);
        if (!"GUIDE".equals(session.getScene())) {
            throw new ServiceException("仅支持导购会话转接", ResultCode.INVALID_PARA.getCode());
        }
        Long house = req.getHouseId() == null ? session.getContextHouseId() : req.getHouseId();
        List<MessageVO> history = recent(session.getId(), user);
        List<Long> prior = local.priorIds(history);
        if (house == null && prior.size() == 1) {
            house = prior.get(0);
        }
        var questions = history.stream().filter(m -> "USER".equals(m.getRole()))
                .map(MessageVO::getContent).toList();
        String last = questions.isEmpty() ? session.getTitle() : questions.get(questions.size() - 1);
        var demand = GuideRules.criteria(questions);
        String area = StringUtils.defaultString(demand.getCityName()) + StringUtils.defaultString(demand.getRegionName());
        String budget = demand.getMaxPrice() == null ? "" : "预算上限" + demand.getMaxPrice() + "元/月，";
        if (demand.getMinPrice() != null) {
            budget = "预算" + demand.getMinPrice() + "至" + Objects.toString(demand.getMaxPrice(), "不限") + "元/月，";
        }
        String focus = house != null ? "#" + house : prior.isEmpty() ? "待定" : prior.stream().limit(2).toList().toString();
        String summary = area + budget + "关注房源" + focus + "，待跟进：" + last;
        // 2. 由人工服务重新鉴权，成功投递后记录人工会话编号
        ChatHandoffDTO dto = new ChatHandoffDTO();
        dto.setUserId(user);
        dto.setHouseId(house);
        dto.setTargetId(req.getTargetId());
        dto.setSummary(StringUtils.left(summary.replaceAll("1[0-9]{10}", "（电话已隐藏）"), 120));
        var response = chat.handoff(tenant.getAuthorization(), dto);
        if (response == null || response.getCode() != ResultCode.SUCCESS.getCode() || response.getData() == null
                || !user.equals(response.getData().getUserId())) {
            throw new ServiceException("转接失败，请稍后重试");
        }
        var result = response.getData();
        mapper.handoff(session.getId(), user, result.getId());
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("chatSessionId", result.getId());
        target.put("targetId", result.getTargetId());
        target.put("houseId", house);
        target.put("summary", dto.getSummary());
        return target;
    }
}
