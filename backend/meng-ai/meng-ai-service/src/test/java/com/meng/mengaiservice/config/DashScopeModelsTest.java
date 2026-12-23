package com.meng.mengaiservice.config;

import com.meng.mengaiservice.rag.rerank.DashScopeRerankClient;
import com.meng.mengcommondomain.exception.ServiceException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/** 仅使用回环模拟接口验证 Spring AI 与当前 Spring Boot 版本的兼容性。 */
class DashScopeModelsTest {

    @Test
    void missingKeyDegradesWithoutNetwork() {
        AiProperties properties = new AiProperties();
        DashScopeModels models = new DashScopeModels(properties);
        assertThatThrownBy(models::chat).isInstanceOf(ServiceException.class).hasMessageContaining("DASHSCOPE_API_KEY");
        assertThatThrownBy(() -> models.embed("押金")).isInstanceOf(ServiceException.class);
        assertThat(new DashScopeRerankClient(properties).scores("押金", List.of("退款"))).isEmpty();
    }

    @Test
    void readsCompatibleChatEmbeddingAndNativeRerank() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AiProperties properties = new AiProperties();
        var settings = properties.getDashscope();
        settings.setApiKey(UUID.randomUUID().toString());
        settings.setDimensions(2);
        settings.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
        settings.setRerankUrl(settings.getBaseUrl() + "/rerank");
        server.createContext("/v1/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String json = switch (path) {
                case "/v1/embeddings" -> """
                        {"data":[{"index":0,"object":"embedding","embedding":[0.4,0.6]}],
                         "model":"text-embedding-v3","usage":{"prompt_tokens":1,"total_tokens":1}}
                        """;
                case "/v1/chat/completions" -> """
                        {"id":"local","model":"qwen-plus","object":"chat.completion","created":1,
                         "choices":[{"index":0,"message":{"role":"assistant","content":"收到"},"finish_reason":"stop"}],
                         "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
                        """;
                case "/v1/rerank" -> """
                        {"output":{"results":[{"index":1,"relevance_score":0.9},{"index":0,"relevance_score":0.2}]}}
                        """;
                default -> "{}";
            };
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        DashScopeRerankClient rerank = new DashScopeRerankClient(properties);
        try {
            DashScopeModels models = new DashScopeModels(properties);
            assertThat(models.embed("测试")).containsExactly(0.4f, 0.6f);
            assertThat(models.chat().prompt("测试").call().content()).isEqualTo("收到");
            assertThat(rerank.scores("退租", List.of("账单", "退租"))).isEqualTo(Map.of(0, 0.2, 1, 0.9));
            assertThat(rerank.scores("退租", List.of("账单"))).isEmpty();
        } finally {
            server.stop(0);
        }
        assertThat(rerank.scores("退租", List.of("账单"))).isEmpty();
    }
}
