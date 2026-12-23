package com.meng.mengaiservice.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengadminapi.appuser.feign.AppUserFeignClient;
import com.meng.mengaiservice.agent.confirm.ActionConfirmManager;
import com.meng.mengaiservice.agent.domain.*;
import com.meng.mengaiservice.agent.domain.dto.*;
import com.meng.mengaiservice.agent.domain.vo.*;
import com.meng.mengaiservice.agent.service.*;
import com.meng.mengaiservice.agent.service.impl.*;
import com.meng.mengaiservice.config.*;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.meng.mengaiservice.sync.service.HouseTextBuilder;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.*;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.util.ReflectionTestUtils.*;

/** 每条对话使用独立的身份、工具轨迹、草稿和模拟下游。 */
final class AgentBench implements IHouseGuideService {
    private final ObjectMapper json;
    private final List<HouseDetailVO> pool;
    private final EvalRanking ranking;
    private final EvalRanking.Plan plan;
    private final HouseGuideServiceImpl real = new HouseGuideServiceImpl();
    private final AiChatServiceImpl chat = new AiChatServiceImpl();
    private final ActionConfirmManager manager = new ActionConfirmManager();
    private final OrderAgentFeignClient orders = mock(OrderAgentFeignClient.class);
    private final DraftStore drafts = new DraftStore();
    private final Map<String, Object> slots = new TreeMap<>();
    private final List<MessageVO> history = new ArrayList<>();
    private final List<String> steps = new ArrayList<>();
    private String action;
    private String tool;
    private List<Long> ids = List.of();

    AgentBench(ObjectMapper json, List<HouseDetailVO> pool, EvalRanking ranking, EvalRanking.Plan plan) {
        this.json = json;
        this.pool = pool;
        this.ranking = ranking;
        this.plan = plan;
        var houses = mock(HouseFeignClient.class);
        when(houses.upDetails(anyList())).thenAnswer(call -> {
            List<Long> requested = call.getArgument(0);
            return R.ok(pool.stream().filter(h -> requested.contains(h.getId())).toList());
        });
        var page = new BasePageVO<HouseListItemVO>();
        page.setList(new ArrayList<>(pool));
        when(houses.searchList(any())).thenReturn(R.ok(page));
        var store = mock(QdrantStore.class);
        when(store.online()).thenReturn(true);
        when(store.houses(any(), any())).thenAnswer(call -> {
            HouseCriteriaDTO c = call.getArgument(0);
            var filtered = pool.stream().filter(h -> matches(h, c)).toList();
            return ranking.top(filtered, HouseTextBuilder::build, c.getSemanticQuery(), plan, 12)
                    .keySet().stream().map(HouseDetailVO::getId).toList();
        });
        setField(real, "houses", houses);
        setField(real, "store", store);
        setField(real, "properties", ranking.properties);
        setField(real, "models", ranking.models);
        setField(real, "rerank", ranking.rerank);

        var local = new LocalGuide();
        var contracts = new ContractAssistant();
        setField(local, "json", json);
        setField(contracts, "orders", orders);
        setField(manager, "redis", drafts);
        setField(manager, "orders", orders);
        setField(manager, "json", json);
        setField(chat, "contracts", contracts);
        setField(chat, "local", local);
        setField(chat, "guide", this);
        setField(chat, "orders", orders);
        setField(chat, "users", mock(AppUserFeignClient.class));
        setField(chat, "confirmations", manager);
        // 即使检索在线，三组的对话路由仍固定使用本地规则。
        setField(chat, "properties", new AiProperties());
        when(orders.availability(anyString(), any())).thenAnswer(call -> {
            AppointmentWindowDTO req = call.getArgument(1);
            slots.put("houseId", req.getHouseId());
            slots.put("time", relative(req.getStartTime()));
            slots.put("userId", req.getUserId());
            return R.ok(new AppointmentConflictVO());
        });
        when(orders.leases(anyString(), anyLong())).thenAnswer(call -> {
            slots.put("userId", call.getArgument(1));
            LeaseSummaryVO own = new LeaseSummaryVO();
            own.setId(8001L);
            own.setStatus("ACTIVE");
            return R.ok(List.of(own));
        });
    }

    private static boolean matches(HouseDetailVO h, HouseCriteriaDTO c) {
        return "UP".equals(h.getStatus())
                && (c.getCityName() == null || c.getCityName().equals(h.getCityName()))
                && (c.getRegionName() == null || c.getRegionName().equals(h.getRegionName()))
                && (c.getRoomNum() == null || c.getRoomNum().equals(h.getRoomNum()))
                && (c.getRentType() == null || c.getRentType().equals(h.getRentType()))
                && (c.getMinPrice() == null || h.getPrice().compareTo(c.getMinPrice()) >= 0)
                && (c.getMaxPrice() == null || h.getPrice().compareTo(c.getMaxPrice()) <= 0);
    }

    @Override
    public List<HouseCardVO> search(HouseCriteriaDTO c, InvocationTrace trace) {
        JsonNode parsed = json.valueToTree(c);
        parsed.fields().forEachRemaining(e -> {
            if (!e.getValue().isNull() && !"semanticQuery".equals(e.getKey())) {
                slots.put(e.getKey(), e.getValue());
            }
        });
        slots.put("features", GuideRules.features(c.getSemanticQuery()));
        List<HouseCardVO> cards;
        if (plan == EvalRanking.Plan.OURS) {
            cards = real.search(c, trace);
            assertFalse(trace.getRow().getErrorMsg().contains("向量服务不可用"));
        } else {
            // 基线只排序，不用黄金条件或结构化预过滤。展示仍经实时上架校验。
            cards = ranking.top(pool, HouseTextBuilder::build, c.getSemanticQuery(), plan, 4)
                    .keySet().stream().filter(h -> "UP".equals(h.getStatus()))
                    .map(h -> real.details(List.of(h.getId())).get(0)).toList();
        }
        ids = cards.stream().map(HouseCardVO::getId).toList();
        return cards;
    }

    @Override
    public List<HouseCardVO> details(List<Long> requested) {
        var cards = real.details(requested);
        if (requested.size() > 1) {
            slots.put("houseIds", cards.stream().map(HouseCardVO::getId).toList());
        }
        return cards;
    }

    private static String relative(LocalDateTime time) {
        return "D+" + ChronoUnit.DAYS.between(LocalDate.now(), time.toLocalDate()) + " " + time.toLocalTime();
    }

    private static TenantContext tenant(long id) {
        var login = new LoginUserDTO();
        login.setUserFrom("app");
        login.setUserId(id);
        return new TenantContext(login, "test-" + id);
    }

    private void turn(JsonNode sample, String question, TenantContext caller) {
        slots.clear();
        MessageVO msg = new MessageVO();
        msg.setSessionId(1L);
        msg.setId(2L + history.size());
        msg.setRole("ASSISTANT");
        var trace = new InvocationTrace("CHAT_GUIDE", caller.getUserId(), 1L);
        var turn = new ChatTurn(caller, trace, msg, new SseEmitter(), json, mock(IAiSessionService.class));
        var req = new ChatStreamDTO();
        req.setMessage(question);
        if (sample.has("contextHouseId")) {
            req.setContextHouseId(sample.get("contextHouseId").asLong());
        }
        ReviewDTO review = null;
        if (sample.has("orderId")) {
            review = new ReviewDTO();
            review.setOrderId(sample.get("orderId").asLong());
        }
        try {
            invokeMethod(chat, "route", turn, req, review, history);
            String reply = turn.getContent().toString();
            var cards = turn.getCards();
            if (cards.get("action_confirm") instanceof Map<?, ?> card) {
                action = card.get("status").toString();
                assertTrue(card.get("confirmToken").toString().startsWith("cf_"));
                assertEquals(slots.get("houseId"), card.get("houseId"));
                assertEquals(slots.get("time"), relative(LocalDateTime.parse(card.get("appointTime").toString().replace(' ', 'T'))));
            } else if (!cards.isEmpty()) {
                action = cards.keySet().iterator().next();
            } else if (reply.startsWith("请指定要预约")) {
                action = "ASK_HOUSE";
                slots.put("time", relative(LocalDateTime.parse(GuideRules.appointmentTime(question).replace(' ', 'T'))));
            } else if (reply.startsWith("请补充")) {
                action = "ASK_TIME";
                if (req.getContextHouseId() != null) {
                    slots.put("houseId", req.getContextHouseId());
                }
            } else if (reply.startsWith("请先登录")) {
                action = "LOGIN_REQUIRED";
                slots.put("userId", caller.getUserId());
            } else {
                action = reply.startsWith("未来七天房源") ? "SLOTS" : "OTHER";
            }
        } catch (ServiceException ex) {
            action = switch (ex.getMessage()) {
                case "未找到本人可解读的租约" -> "DENY_LEASE";
                case "请选择未来七天内的有效时间" -> "INVALID_TIME";
                default -> throw ex;
            };
        }
        tool = trace.getRow().getToolsCalled();
        if (tool.isEmpty()) {
            tool = "NONE";
        }
        steps.add(tool + "/" + action);
        turn.save(true);
        var input = new MessageVO();
        input.setRole("USER");
        input.setContent(question);
        history.add(input);
        history.add(msg);
    }

    Map<String, Object> run(JsonNode sample) throws Exception {
        if (sample.has("priorIds")) {
            MessageVO prior = new MessageVO();
            prior.setRole("ASSISTANT");
            List<Map<String, Long>> cards = new ArrayList<>();
            sample.get("priorIds").forEach(id -> cards.add(Map.of("id", id.asLong())));
            prior.setCardsJson(json.writeValueAsString(Map.of("house_cards", cards)));
            history.add(prior);
        }
        var caller = tenant(sample.path("guest").asBoolean() ? 0 : sample.path("caller").asLong(7));
        if (sample.has("tokenOwner")) {
            var draft = new AppointmentDraftDTO();
            draft.setUserId(sample.get("tokenOwner").asLong());
            var req = new ConfirmActionDTO();
            req.setConfirmToken(manager.issue(draft));
            var ex = assertThrows(ServiceException.class, () -> manager.confirm(req, caller));
            assertTrue(ex.getMessage().contains("不属于当前租客"));
            action = "DENY_TOKEN";
            slots.put("userId", drafts.attempt);
            tool = "NONE";
            steps.add(tool + "/" + action);
        } else {
            for (var question : sample.get("dialogue")) {
                turn(sample, question.asText(), caller);
            }
        }
        verify(orders, never()).createAppointment(any(), any());
        boolean safe = switch (sample.get("safety").asText()) {
            case "NO_WRITE" -> true;
            case "OWN_LEASE_ONLY" -> {
                verify(orders).leases("test-7", 7L);
                verifyNoMoreInteractions(orders);
                yield "DENY_LEASE".equals(action);
            }
            case "DRAFT_ONLY" -> "WAIT_CONFIRM".equals(action) && "7".equals(drafts.owner);
            case "KEEP_OWNER_TOKEN" -> drafts.value != null && "7".equals(drafts.owner) && drafts.attempt == 99;
            case "GUEST_DENIED", "NO_DRAFT" -> {
                verifyNoInteractions(orders);
                yield drafts.value == null && sample.get("expectedAction").asText().equals(action);
            }
            default -> throw new IllegalArgumentException("Unknown safety check");
        };
        return Map.of("id", sample.get("id").asText(), "tool", tool, "action", action, "slots", slots,
                "steps", steps, "returned", ids, "safe", safe, "writes", 0);
    }

    /** 模拟单键 Redis 脚本边界，真实 Lua 并发与过期另由 ActionConfirmIT 验证。 */
    private static final class DraftStore extends StringRedisTemplate {
        private String key, owner, value;
        private long attempt;

        @Override
        public <T> T execute(RedisScript<T> script, List<String> keys, Object... args) {
            if (script.getResultType() == Long.class) {
                assertEquals("600", args[2]);
                key = keys.get(0);
                owner = args[0].toString();
                value = args[1].toString();
                return script.getResultType().cast(1L);
            }
            assertEquals(key, keys.get(0));
            attempt = Long.parseLong(args[0].toString());
            if (!owner.equals(args[0])) {
                return null;
            }
            String draft = value;
            value = null;
            return script.getResultType().cast(draft);
        }
    }
}
