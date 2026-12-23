package com.meng.mengaiservice.rag.rerank;

import com.fasterxml.jackson.databind.JsonNode;
import com.meng.mengaiservice.config.AiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * 调用百炼原生重排接口（默认 gte-rerank-v2），用问题与候选全文重新判断相关性。
 * 以请求下标关联切片，避免相同正文之间发生错配。只交付完整映射，失败时以空映射通知调用方沿用 RRF。
 */
@Slf4j
@Component
public class DashScopeRerankClient {

    private final AiProperties.Dashscope settings;
    private final RestClient client;

    /** 初始化短超时 HTTP 客户端。 */
    public DashScopeRerankClient(AiProperties properties) {
        settings = properties.getDashscope();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(5000);
        client = RestClient.builder().requestFactory(factory).build();
    }

    /** 仅接受完整有效的重排结果，空映射表示应保留融合顺序。 */
    public Map<Integer, Double> scores(String query, List<String> documents) {
        return scores(query, documents, tokens -> { });
    }

    /** 将百炼返回的重排 Token 计入调用链。 */
    public Map<Integer, Double> scores(String query, List<String> documents, IntConsumer usage) {
        if (!settings.configured() || documents.isEmpty()) {
            return Map.of();
        }
        try {
            // 1. 按融合顺序发送，避免回传原文
            JsonNode response = client.post().uri(settings.getRerankUrl())
                    .headers(headers -> headers.setBearerAuth(settings.getApiKey()))
                    .body(Map.of("model", settings.getRerankModel(),
                            "input", Map.of("query", query, "documents", documents),
                            "parameters", Map.of("top_n", documents.size(), "return_documents", false)))
                    .retrieve().body(JsonNode.class);

            // 即使后续校验丢弃这批结果，远端已处理请求，仍需记录本次用量。
            usage.accept(response.path("usage").path("total_tokens").asInt());
            // 2. 校验每个下标与分数，拒绝局部覆盖
            Map<Integer, Double> result = new HashMap<>();
            for (JsonNode row : response.path("output").path("results")) {
                int index = row.path("index").asInt(-1);
                double score = row.path("relevance_score").asDouble(Double.NaN);
                // 缺失分数用 NaN 标记。isFinite 排除 NaN 和无穷值。put 返回旧值，非空说明下标重复。
                if (!row.path("index").isIntegralNumber() || index < 0 || index >= documents.size()
                        || !Double.isFinite(score) || result.put(index, score) != null) {
                    return Map.of();
                }
            }
            // 下标已保证唯一且在范围内，再核对总数才能发现漏项。
            return result.size() == documents.size() ? result : Map.of();
        } catch (RuntimeException e) {
            log.warn("百炼重排不可用，保留 RRF 排序，原因={}", e.getClass().getSimpleName());
            return Map.of();
        }
    }
}
