package com.meng.mengaiservice.profile.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 离线槽位提取与多轮预算覆盖。 */
class ProfileServiceImplTest {

    @Test
    void handlesRegionListsWithoutCoercingInvalidItems() {
        var fields = new ObjectMapper().createObjectNode();
        fields.putArray("preferredRegions").add(" 海淀区 ").add("朝阳区");
        fields.putArray("featureTags");
        ProfileServiceImpl.normalizePreferences(fields);
        assertThat(fields.path("preferredRegions").asText()).isEqualTo("海淀区，朝阳区");
        assertThat(fields.path("featureTags").isNull()).isTrue();
        fields.putArray("preferredRegions").addObject();
        assertThatThrownBy(() -> ProfileServiceImpl.normalizePreferences(fields))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requestsJsonObjectAndReadsNullablePreferences() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var format = new AtomicReference<String>();
        var json = new ObjectMapper();
        server.createContext("/v1/chat/completions", exchange -> {
            format.set(json.readTree(exchange.getRequestBody()).path("response_format").path("type").asText());
            byte[] body = """
                    {"id":"test","model":"qwen-plus","object":"chat.completion","created":1,
                     "choices":[{"index":0,"message":{"role":"assistant","content":"{\\"budgetMax\\":6500,\\"rentType\\":null,\\"intentLevel\\":\\"HIGH\\",\\"aiSummary\\":\\"跟进看房\\"}"},"finish_reason":"stop"}],
                     "usage":{"prompt_tokens":30,"completion_tokens":20,"total_tokens":50}}
                    """.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            var props = new AiProperties();
            props.getDashscope().setApiKey(UUID.randomUUID().toString());
            props.getDashscope().setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            var service = new ProfileServiceImpl();
            ReflectionTestUtils.setField(service, "properties", props);
            ReflectionTestUtils.setField(service, "models", new DashScopeModels(props));
            ReflectionTestUtils.setField(service, "json", json);
            var trace = new InvocationTrace("PROFILE_EXTRACT", 1L, 1L);
            var profile = service.fromModel(List.of("北京6500以内，不限租赁类型，帮我约看"), trace);
            assertThat(format.get()).isEqualTo("json_object");
            assertThat(profile.getBudgetMax()).isEqualByComparingTo("6500");
            assertThat(profile.getRentType()).isNull();
            assertThat(trace.getRow().getTotalTokens()).isEqualTo(50);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void extractsPreferencesAndFollowsLatestBudget() {
        var profile = ProfileServiceImpl.rules(List.of("深圳市南山区两居整租，3000-4500，近地铁", "预算降到3500元，想预约"));
        assertThat(profile.getBudgetMax()).isEqualByComparingTo("3500");
        assertThat(profile.getPreferredRegions()).isEqualTo("南山区");
        assertThat(profile.getPreferredRoomNum()).isEqualTo("two");
        assertThat(profile.getRentType()).isEqualTo("whole");
        assertThat(profile.getFeatureTags()).contains("近地铁");
        assertThat(profile.getIntentLevel()).isEqualTo("HIGH");
    }

    @Test
    void ignoresDatesAndIdentifiers() {
        var profile = ProfileServiceImpl.rules(List.of("预约 #20000001 2026-12-25 15:00:00"));
        assertThat(profile.getBudgetMax()).isNull();
    }
}
