package com.meng.mengaiservice.agent.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengadminapi.appuser.feign.AppUserFeignClient;
import com.meng.mengaiservice.agent.confirm.ActionConfirmManager;
import com.meng.mengaiservice.agent.domain.*;
import com.meng.mengaiservice.agent.domain.dto.HouseCriteriaDTO;
import com.meng.mengaiservice.agent.domain.vo.*;
import com.meng.mengaiservice.agent.service.*;
import com.meng.mengaiservice.agent.service.impl.HouseGuideServiceImpl;
import com.meng.mengaiservice.config.*;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.meng.mengaiservice.rag.rerank.DashScopeRerankClient;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.menghouseapi.domain.vo.*;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 请求级工具与真实 Spring AI 流式工具回调，外部服务仅在回环地址模拟。 */
@ExtendWith(MockitoExtension.class)
class HouseGuideToolsTest {

    @Mock
    private HouseFeignClient houses;

    @Mock
    private OrderAgentFeignClient orders;

    @Mock
    private AppUserFeignClient users;

    @Mock
    private ActionConfirmManager confirmations;

    @Mock
    private QdrantStore store;

    @Mock
    private DashScopeModels models;

    @Mock
    private DashScopeRerankClient rerank;

    @Spy
    private AiProperties properties = new AiProperties();

    @InjectMocks
    private HouseGuideServiceImpl guide;

    private HouseGuideTools tools;
    private ChatTurn turn;
    private final String header = UUID.randomUUID().toString();

    @BeforeEach
    void init() {
        LoginUserDTO login = new LoginUserDTO();
        login.setUserId(42L);
        login.setUserFrom("app");
        MessageVO msg = new MessageVO();
        msg.setId(2L);
        msg.setSessionId(1L);
        turn = new ChatTurn(new TenantContext(login, header), new InvocationTrace("CHAT_GUIDE", 42L, 1L),
                msg, new SseEmitter(), new ObjectMapper(), mock(IAiSessionService.class));
        tools = new HouseGuideTools(turn, guide, orders, users, confirmations);
        properties.getDashscope().setApiKey(UUID.randomUUID().toString());
    }

    private HouseDetailVO row(long id, String price, String device) {
        HouseDetailVO house = new HouseDetailVO();
        house.setId(id);
        house.setTitle("测试房源");
        house.setPrice(new BigDecimal(price));
        house.setArea(new BigDecimal("30"));
        house.setStatus("UP");
        house.setDeviceNames(List.of("空调", device));
        return house;
    }

    @Test
    void denseRecallFiltersLivePricesAndReranks() {
        HouseCriteriaDTO query = new HouseCriteriaDTO();
        query.setMaxPrice(new BigDecimal("3500"));
        query.setSemanticQuery("安静");
        float[] vector = {1, 0};
        when(store.online()).thenReturn(true);
        when(models.embed(eq("安静"), any())).thenReturn(vector);
        when(store.houses(query, vector)).thenReturn(List.of(1L, 2L, 3L));
        when(houses.upDetails(any())).thenReturn(R.ok(List.of(row(1,"3200","沙发"), row(2,"4000","冰箱"), row(3,"3000","床"))));
        when(rerank.scores(eq("安静"), any(), any())).thenReturn(Map.of(1, 0.9, 0, 0.4));
        assertThat(tools.searchHouses(query)).extracting(HouseCardVO::getId).containsExactly(3L, 1L);
        verify(houses, never()).searchList(any());
    }

    @Test
    void offlineFallsBackToFeign() {
        BasePageVO<HouseListItemVO> page = new BasePageVO<>();
        page.setList(List.of(row(1,"3000","床")));
        when(houses.searchList(any())).thenReturn(R.ok(page));
        when(houses.upDetails(List.of(1L))).thenReturn(R.ok(List.of(row(1,"3100","床"))));
        assertThat(tools.searchHouses(new HouseCriteriaDTO()).get(0).getPrice()).isEqualByComparingTo("3100");
        assertThat(turn.getTrace().getRow().getStatus()).isEqualTo("FALLBACK");
        verifyNoInteractions(models);
    }

    @Test
    void comparesPriceAndDeviceDifferences() {
        when(houses.upDetails(any())).thenReturn(R.ok(List.of(row(1,"3200","冰箱"), row(2,"3000","床"))));
        var first = tools.compareHouses(List.of(1L, 2L)).get(0);
        assertThat(first.getUnitPrice()).isEqualByComparingTo("106.67");
        assertThat(first.getDifferentDevices()).containsExactly("冰箱");
    }

    @Test
    void explicitDraftDoesNotCompeteWithSlotLookup() {
        assertThat(tools.callbacks("帮我约后天下午3点看第一套"))
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactlyInAnyOrder("searchHouses", "compareHouses", "proposeAppointment");
        assertThat(tools.callbacks("先查一下后天的档期，不要预约"))
                .extracting(tool -> tool.getToolDefinition().name()).contains("checkAppointmentSlots");
    }

    @Test
    void verifiesAvailabilityAndIssuesDraftWithoutBooking() {
        String time = LocalDateTime.now().plusDays(1).withNano(0).toString();
        var busy = new AppointmentConflictVO();
        busy.setUserConflict(true);
        when(houses.upDetails(any())).thenReturn(R.ok(List.of(row(1,"3200","冰箱"))));
        when(orders.availability(eq(header), argThat(req -> req.getUserId().equals(42L))))
                .thenReturn(R.ok(busy), R.ok(busy), R.ok(new AppointmentConflictVO()));
        assertThat(tools.checkAppointmentSlots(1L, time)).isSameAs(busy);
        assertThat(tools.proposeAppointment(1L, time, "")).contains("已有预约");
        verifyNoInteractions(confirmations);
        when(confirmations.issue(any())).thenReturn(UUID.randomUUID().toString());
        assertThat(tools.proposeAppointment(1L, time, null)).contains("尚未提交");
        assertThat(turn.getCards()).containsKey("action_confirm");
        var card = (Map<?, ?>) turn.getCards().get("action_confirm");
        assertThat(card.get("status")).isEqualTo("WAIT_CONFIRM");
        assertThat(tools.proposeAppointment(1L, time, null)).contains("已有待确认卡");
        verify(confirmations, times(1)).issue(any());
        verify(orders, never()).createAppointment(any(), any());
    }

    @Test
    void realSpringAiStreamInvokesAnnotatedTool() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        List<String> payloads = Collections.synchronizedList(new ArrayList<>());
        properties.getDashscope().setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
        server.createContext("/v1/chat/completions", exchange -> {
            payloads.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean tool = calls.incrementAndGet() == 1;
            String delta = tool ? """
                    {"role":"assistant","tool_calls":[{"index":0,"id":"call_1","type":"function","function":{"name":"compareHouses","arguments":"{\\"houseIds\\":[1,2]}"}}]}
                    """ : """
                    {"role":"assistant","content":"对比完成"}
                    """;
            String chunk = """
                    {"id":"local","model":"qwen-plus","created":1,"object":"chat.completion.chunk","choices":[{"index":0,"delta":%s,"finish_reason":null}]}
                    """.formatted(delta.strip());
            String end = """
                    {"id":"local","model":"qwen-plus","created":1,"object":"chat.completion.chunk","choices":[{"index":0,"delta":{},"finish_reason":"%s"}]}
                    """.formatted(tool ? "tool_calls" : "stop");
            byte[] bytes = ("data: " + chunk + "\ndata: " + end + "\ndata: [DONE]\n\n").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            when(houses.upDetails(List.of(1L, 2L))).thenReturn(R.ok(List.of(row(1,"3200","冰箱"), row(2,"3000","床"))));
            var stream = new DashScopeModels(properties).chat().prompt().user("对比房源")
                    .toolCallbacks(tools.callbacks("对比房源")).stream();
            String result = stream.content().collectList().map(list -> String.join("", list))
                    .block(java.time.Duration.ofSeconds(10));
            assertThat(result).contains("对比完成");
            assertThat(turn.getCards()).containsKey("comparison_card");
            assertThat(payloads).hasSize(2);
            assertThat(payloads.get(0)).contains("proposeAppointment", "searchHouses", "checkAppointmentSlots")
                    .contains("直接调用 proposeAppointment", "自动核验档期")
                    .doesNotContain(header, "userId", "confirmToken");
        } finally {
            server.stop(0);
        }
    }
}
