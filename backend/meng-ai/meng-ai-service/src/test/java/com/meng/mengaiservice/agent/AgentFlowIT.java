package com.meng.mengaiservice.agent;

import com.fasterxml.jackson.databind.*;
import com.meng.mengadminapi.appuser.feign.AppUserFeignClient;
import com.meng.mengaiservice.agent.service.ChatRateLimiter;
import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiapi.constants.AiMqConstants;
import com.meng.mengaiservice.profile.domain.dto.ProfileTaskDTO;
import com.meng.mengaiservice.profile.service.IProfileService;
import com.meng.mengaiservice.rag.domain.dto.KnowledgeSaveDTO;
import com.meng.mengaiservice.rag.service.IKnowledgeService;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatapi.feign.ChatHandoffFeignClient;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import com.meng.menghouseapi.domain.vo.*;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderapi.domain.vo.*;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 显式启用双隔离实例，除数据库与 Redis 外全部模拟外部依赖。 */
@EnabledIfSystemProperty(named = "ai.test.mysql.port", matches = "[1-9][0-9]{4}")
@EnabledIfSystemProperty(named = "ai.test.redis.port", matches = "[1-9][0-9]{4}")
@SpringBootTest(properties = {
        "spring.cloud.nacos.config.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.discovery.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${ai.test.mysql.port}/renthousejava_dev",
        "spring.datasource.username=root", "spring.datasource.password=",
        "spring.data.redis.host=127.0.0.1", "spring.data.redis.port=${ai.test.redis.port}",
        "ai.dashscope.api-key=", "ai.qdrant.rest-port=1"
})
@AutoConfigureMockMvc
class AgentFlowIT {

    @Resource
    private MockMvc mvc;

    @Resource
    private ObjectMapper json;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private JdbcTemplate jdbc;

    @Resource
    private IProfileService profiles;

    @Resource
    private IKnowledgeService knowledge;

    @Resource
    private ChatRateLimiter limiter;

    @Resource
    private AiProperties properties;

    @MockBean
    private DashScopeModels models;

    @MockBean
    private com.meng.mengaiservice.rag.rerank.DashScopeRerankClient rerank;

    @MockBean
    private HouseFeignClient houses;

    @MockBean
    private OrderAgentFeignClient orders;

    @MockBean
    private AppUserFeignClient users;

    @MockBean
    private ChatHandoffFeignClient chat;

    @MockBean
    private TokenService tokens;

    @MockBean
    private RabbitTemplate rabbit;

    private final LoginUserDTO user = new LoginUserDTO();
    private final String auth = UUID.randomUUID().toString();

    @BeforeEach
    void init() {
        assertThat(jdbc.queryForObject("SELECT @@port", Integer.class)).isEqualTo(Integer.getInteger("ai.test.mysql.port"));
        user.setUserFrom("app");
        user.setUserId(100000L + new Random().nextInt(500000));
        user.setUserName("测试租客");
        when(tokens.getLoginUser(any(HttpServletRequest.class))).thenReturn(user);
        when(tokens.getLoginUser()).thenReturn(user);
        HouseDetailVO a = house(20000001L, "阳光花园", "洗衣机");
        HouseDetailVO b = house(20000002L, "怡景花园", "冰箱");
        BasePageVO<HouseListItemVO> page = new BasePageVO<>();
        page.setList(List.of(a, b));
        when(houses.searchList(any())).thenReturn(R.ok(page));
        when(houses.upDetails(List.of(a.getId(), b.getId()))).thenReturn(R.ok(List.of(b, a)));
        when(houses.upDetails(List.of(a.getId()))).thenReturn(R.ok(List.of(a)));
        when(orders.availability(eq(auth), any())).thenReturn(R.ok(new AppointmentConflictVO()));
    }

    private HouseDetailVO house(long id, String title, String device) {
        HouseDetailVO house = new HouseDetailVO();
        house.setId(id);
        house.setStatus("UP");
        house.setPrice(new BigDecimal("3200"));
        house.setArea(new BigDecimal("40"));
        house.setTitle(title);
        house.setRegionName("南山区");
        house.setRoomNum("two");
        house.setRentType("whole");
        house.setDeviceNames(List.of("空调", device));
        return house;
    }

    private String stream(String path, Object body) throws Exception {
        var request = mvc.perform(post(path).header("Authorization", auth).contentType("application/json")
                        .content(json.writeValueAsBytes(body)))
                .andExpect(request().asyncStarted()).andReturn();
        request.getAsyncResult(10000);
        var response = mvc.perform(asyncDispatch(request)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("X-Accel-Buffering", "no")).andReturn().getResponse();
        return response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private JsonNode frame(String body, String event) throws Exception {
        String marker = "event:" + event + "\ndata:";
        assertThat(body).contains(marker);
        return json.readTree(body.substring(body.indexOf(marker) + marker.length()).split("\n")[0]);
    }

    @Test
    void chatCompareConfirmAndProtectHistory() throws Exception {
        String path = "/nologin/chat/stream";
        String found = stream(path, Map.of("message", "南山区整租两居预算3500元以内"));
        assertThat(found).containsSubsequence("event:meta", "event:tool_status", "event:house_cards", "event:delta", "event:done");
        assertThat(frame(found, "done").get("status").asText()).isEqualTo("FALLBACK");
        long id = frame(found, "meta").get("sessionId").asLong();
        assertThat(redis.opsForList().size("ai:mem:" + id)).isEqualTo(2);
        assertThat(redis.getExpire("ai:mem:" + id)).isBetween(86380L, 86400L);
        String compared = stream(path, Map.of("sessionId", id, "message", "对比前两套"));
        JsonNode first = frame(compared, "comparison_card").get(0);
        assertThat(first.get("unitPrice").asDouble()).isEqualTo(80);
        assertThat(first.get("differentDevices").toString()).contains("洗衣机").doesNotContain("空调");
        String proposed = stream(path, Map.of("sessionId", id, "message", "帮我约明天下午3点看第一套"));
        assertThat(proposed).containsSubsequence("event:meta", "event:action_confirm", "event:delta", "event:done");
        verify(orders, never()).createAppointment(any(), any());
        String token = frame(proposed, "action_confirm").get("confirmToken").asText();
        when(orders.createAppointment(eq(auth), any())).thenReturn(R.ok(99L));
        String input = json.writeValueAsString(Map.of("confirmToken", token));
        mvc.perform(post("/agent/confirm-action").header("Authorization", auth).contentType("application/json").content(input))
                .andExpect(jsonPath("$.data.appointmentId").value(99));
        mvc.perform(post("/agent/confirm-action").header("Authorization", auth).contentType("application/json").content(input))
                .andExpect(status().isConflict());
        verify(orders, times(1)).createAppointment(eq(auth), any());
        mvc.perform(get("/session/" + id + "/messages").header("Authorization", auth))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUBMITTED")));
        user.setUserId(user.getUserId() + 1);
        mvc.perform(get("/session/" + id + "/messages").header("Authorization", auth)).andExpect(status().isForbidden());
        mvc.perform(delete("/session/" + id).header("Authorization", auth)).andExpect(status().isForbidden());
    }

    @Test
    void profileHandoffAndDashboard() throws Exception {
        String text = stream("/nologin/chat/stream", Map.of("message", "南山区整租两居预算3500元以内，近地铁"));
        long id = frame(text, "meta").get("sessionId").asLong();
        ProfileTaskDTO task = new ProfileTaskDTO();
        task.setUserId(user.getUserId());
        task.setSessionId(id);
        profiles.extract(task);
        assertThat(profiles.find(user.getUserId()).getBudgetMax()).isEqualByComparingTo("3500");
        ChatSessionVO target = new ChatSessionVO();
        target.setId(88L);
        target.setUserId(user.getUserId());
        target.setTargetId(2L);
        when(chat.handoff(eq(auth), any())).thenReturn(R.ok(target));
        mvc.perform(post("/chat/handoff").header("Authorization", auth).contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of("sessionId", id))))
                .andExpect(jsonPath("$.data.chatSessionId").value(88));
        mvc.perform(get("/admin/monitor/overview")).andExpect(status().isForbidden());
        user.setUserFrom("sys");
        mvc.perform(get("/admin/profile/" + user.getUserId())).andExpect(jsonPath("$.data.preferredRoomNum").value("two"));
        mvc.perform(get("/admin/monitor/overview")).andExpect(jsonPath("$.data.trends.length()").value(7))
                .andExpect(jsonPath("$.data.toolCount").value(org.hamcrest.Matchers.greaterThan(0)));
        mvc.perform(get("/admin/monitor/logs").param("scene", "PROFILE_EXTRACT").param("userId", user.getUserId().toString()))
                .andExpect(jsonPath("$.data.list[0].status").value("FALLBACK"));
    }

    @Test
    void contractAndGuestBoundaries() throws Exception {
        KnowledgeSaveDTO doc = new KnowledgeSaveDTO();
        doc.setTitle("押金");
        doc.setMarkdownContent("## 押金退还\n按交接清单核算退租押金。");
        Long docId = knowledge.save(doc);
        try {
            String review = stream("/contract/review/stream", Map.of("contractText", "提前退租押金不退"));
            assertThat(review).containsSubsequence("event:meta", "event:citations", "event:delta", "高风险", "event:done");
            when(orders.leases(auth, user.getUserId())).thenReturn(R.ok(List.of()));
            assertThat(stream("/contract/review/stream", Map.of("orderId", 123))).contains("event:error");
            when(tokens.getLoginUser(any(HttpServletRequest.class))).thenReturn(null);
            String guest = stream("/nologin/chat/stream", Map.of("message", "帮我约明天下午3点看房"));
            assertThat(guest).contains("请先登录").doesNotContain("action_confirm");
            String rules = stream("/nologin/chat/stream", Map.of("message", "押金退还", "scene", "CONTRACT"));
            assertThat(frame(rules, "citations").size()).isPositive();
            assertThat(frame(rules, "meta").get("sessionId").isNull()).isTrue();
        } finally {
            knowledge.delete(docId);
        }
    }

    @Test
    void adminDebugAndLogFilters() throws Exception {
        user.setUserFrom("sys");
        mvc.perform(post("/admin/knowledge/debug-retrieve").contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of("query", "退租", "topK", 3))))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/monitor/logs").param("scene", "RAG_DEBUG")
                        .param("keyword", "mysql").param("userId", user.getUserId().toString())
                        .param("status", "FALLBACK").param("pageSize", "1"))
                .andExpect(jsonPath("$.data.totals").value(1))
                .andExpect(jsonPath("$.data.list[0].scene").value("RAG_DEBUG"));
    }

    @Test
    void deletesSessionAndRejectsContinuation() throws Exception {
        String path = "/nologin/chat/stream";
        String found = stream(path, Map.of("message", "帮我找房"));
        long id = frame(found, "meta").get("sessionId").asLong();
        mvc.perform(delete("/session/" + id).header("Authorization", auth)).andExpect(status().isOk());
        assertThat(redis.hasKey("ai:mem:" + id)).isFalse();
        mvc.perform(post(path).header("Authorization", auth).contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of("message", "对比前两套", "sessionId", id))))
                .andExpect(status().isForbidden());
    }

    @Test
    void modelAndRabbitFailuresKeepLocalFlow() throws Exception {
        when(models.chat()).thenThrow(new IllegalStateException("模拟上游不可用"));
        doThrow(new IllegalStateException("模拟队列异常")).when(rabbit)
                .convertAndSend(eq(AiMqConstants.PROFILE_QUEUE), any(ProfileTaskDTO.class));
        properties.getDashscope().setApiKey(UUID.randomUUID().toString());
        try {
            String found = stream("/nologin/chat/stream", Map.of("message", "南山区预算3500，近地铁"));
            assertThat(found).containsSubsequence("event:house_cards", "event:delta", "event:done", "FALLBACK");
            org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(5))
                    .until(() -> profiles.find(user.getUserId()) != null);
            assertThat(profiles.find(user.getUserId()).getFeatureTags()).contains("近地铁");
            verify(models, atLeast(2)).chat();
        } finally {
            properties.getDashscope().setApiKey("");
        }
    }

    @Test
    void positiveOwnLeaseAndHistoryWindow() throws Exception {
        LeaseSummaryVO lease = new LeaseSummaryVO();
        lease.setId(7L);
        lease.setStatus("ACTIVE");
        lease.setContractRemark("租期内押金不退");
        when(orders.leases(auth, user.getUserId())).thenReturn(R.ok(List.of(lease)));
        String result = stream("/contract/review/stream", Map.of("orderId", 7));
        assertThat(result).contains("高风险", "不退", "event:done");
        long id = frame(result, "meta").get("sessionId").asLong();
        for (int i = 0; i < 6; i++) {
            stream("/nologin/chat/stream", Map.of("scene", "CONTRACT", "message", "租务费用", "sessionId", id));
        }
        assertThat(redis.opsForList().size("ai:mem:" + id)).isEqualTo(12);
        assertThat(redis.opsForList().index("ai:mem:" + id, 0)).doesNotContain("审查本人租约");
    }

    @Test
    void rollingLimitRejectsSixteenthCall() {
        for (int i = 0; i < 15; i++) {
            limiter.check(user.getUserId(), "127.0.0.1");
        }
        assertThatThrownBy(() -> limiter.check(user.getUserId(), "127.0.0.1")).isInstanceOf(ServiceException.class);
    }
}
