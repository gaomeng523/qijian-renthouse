package com.meng.mengaiservice.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengaiservice.agent.domain.dto.HouseCriteriaDTO;
import io.qdrant.client.ConditionFactory;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.QueryFactory;
import io.qdrant.client.WithPayloadSelectorFactory;
import io.qdrant.client.grpc.Points;
import jakarta.annotation.PreDestroy;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 统一管理 Qdrant 集合和点。集合维护、写入、房源查询走 REST，知识稠密召回走 gRPC。
 * 把必须满足的条件放入 Payload 过滤器，在限定范围内选近邻，避免无效候选占满前几名。
 * 点的身份由业务层决定，存储层按传入的 UUID 覆盖写入。
 */
@Component
public class QdrantStore {

    private final AiProperties.Qdrant settings;
    private final int dimensions;
    private final RestClient rest;
    private QdrantClient client;

    /** 仅初始化本地配置，向量库连接推迟到业务请求。 */
    public QdrantStore(AiProperties properties) {
        settings = properties.getQdrant();
        dimensions = properties.getDashscope().getDimensions();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(800);
        factory.setReadTimeout(4000);
        rest = RestClient.builder().requestFactory(factory)
                .baseUrl("http://" + settings.getHost() + ":" + settings.getRestPort()).build();
    }

    /** 探测 REST 服务，离线时返回 false。 */
    public boolean online() {
        try {
            // 只用短超时 REST 请求探活，离线时调用方可跳过向量分支。探活成功也不能保证 gRPC 查询成功。
            return rest.get().uri("/collections").retrieve().body(JsonNode.class)
                    .path("result").path("collections").isArray();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 按需创建余弦集合并补建缺失的过滤字段索引。 */
    public synchronized void ensure(String collection) {
        // 1. 校验已有集合，拒绝隐式重建或覆盖错误维度的向量
        String path = "/collections/" + collection;
        JsonNode schema = null;
        try {
            JsonNode info = rest.get().uri(path).retrieve().body(JsonNode.class).path("result");
            JsonNode vector = info.path("config").path("params").path("vectors");
            if (vector.path("size").asInt() != dimensions || !"Cosine".equals(vector.path("distance").asText())) {
                throw new ServiceException("向量集合维度或距离度量不匹配");
            }
            schema = info.path("payload_schema");
        } catch (HttpClientErrorException.NotFound missing) {
            rest.put().uri(path).body(Map.of("vectors", Map.of("size", dimensions, "distance", "Cosine")))
                    .retrieve().toBodilessEntity();
        }

        // 2. 仅为缺失字段创建类型匹配的索引
        Map<String, String> fields = collection.equals(settings.getHouses())
                ? Map.of("houseId", "integer", "cityId", "integer", "cityName", "keyword", "regionName", "keyword", "price", "float",
                        "area", "float", "rentType", "keyword", "roomNum", "keyword", "status", "keyword")
                : Map.of("docId", "integer", "chunkId", "integer", "status", "integer", "category", "keyword");
        for (var field : fields.entrySet()) {
            if (schema == null || !schema.has(field.getKey())) {
                rest.put().uri(path + "/index?wait=true")
                        .body(Map.of("field_name", field.getKey(), "field_schema", field.getValue()))
                        .retrieve().toBodilessEntity();
            }
        }
    }

    /** 用已确定的 UUID 写入单点，等待写入完成。 */
    public void upsert(String collection, String uuid, float[] vector, Map<String, Object> payload) {
        // 相同 UUID 重试会替换同一点。wait=true 等待本次写入完成，不能保证与 MySQL 跨库原子提交。
        rest.put().uri("/collections/{name}/points?wait=true", collection)
                .body(Map.of("points", List.of(Map.of("id", uuid, "vector", vector, "payload", payload))))
                .retrieve().toBodilessEntity();
    }

    /** 精确统计集合点数，集合尚未创建时为零。 */
    public long count(String collection) {
        try {
            return rest.post().uri("/collections/{name}/points/count", collection)
                    .body(Map.of("exact", true)).retrieve().body(JsonNode.class).path("result").path("count").asLong();
        } catch (HttpClientErrorException.NotFound missing) {
            return 0;
        }
    }

    /** 按点编号清理下架房源或失效切片，集合不存在视为已清理。 */
    public void delete(String collection, Collection<String> ids) {
        if (ids.isEmpty()) {
            return;
        }
        try {
            rest.post().uri("/collections/{name}/points/delete?wait=true", collection)
                    .body(Map.of("points", ids)).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound missing) {
            // 空集合无需清理
        }
    }

    /** 分批读取集合现有点编号，供重建结束后清理残留点。 */
    public Set<String> pointIds(String collection) {
        Set<String> ids = new HashSet<>();
        Map<String, Object> request = new HashMap<>(Map.of("limit", 256, "with_payload", false, "with_vector", false));
        while (true) {
            JsonNode page = rest.post().uri("/collections/{name}/points/scroll", collection)
                    .body(request).retrieve().body(JsonNode.class).path("result");
            page.path("points").forEach(point -> ids.add(point.path("id").asText()));
            if (!page.hasNonNull("next_page_offset")) {
                return ids;
            }
            // 沿用服务端返回的游标，UUID 点号不能当作递增页码计算。
            request.put("offset", page.get("next_page_offset"));
        }
    }

    /** 返回启用知识点 UUID 到余弦分数的有序映射。 */
    public Map<String, Double> searchKnowledge(float[] vector, int limit) {
        Points.QueryPoints query = Points.QueryPoints.newBuilder().setCollectionName(settings.getKnowledge())
                .setQuery(QueryFactory.nearest(vector)).setLimit(limit)
                .setFilter(Points.Filter.newBuilder().addMust(ConditionFactory.match("status", 1L)))
                .setWithPayload(WithPayloadSelectorFactory.enable(false)).build();
        try {
            // 保留近邻返回顺序，后续 RRF 按遍历顺序计算名次，普通 HashMap 会丢失这一信息。
            Map<String, Double> result = new LinkedHashMap<>();
            for (Points.ScoredPoint point : grpc().queryAsync(query, Duration.ofSeconds(3)).get(4, TimeUnit.SECONDS)) {
                result.put(point.getId().getUuid(), (double) point.getScore());
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("向量召回中断");
        } catch (Exception e) {
            throw new ServiceException("Qdrant 稠密检索不可用");
        }
    }

    /** 过滤上架房源及硬条件，按余弦相似度返回房源编号。 */
    public List<Long> houses(HouseCriteriaDTO criteria, float[] vector) {
        // 1. 限定真实上架状态和字典键
        List<Object> must = new java.util.ArrayList<>();
        must.add(Map.of("key", "status", "match", Map.of("value", "UP")));
        match(must, "cityName", criteria.getCityName());
        match(must, "regionName", criteria.getRegionName());
        match(must, "roomNum", criteria.getRoomNum());
        match(must, "rentType", criteria.getRentType());
        Map<String, Object> range = new HashMap<>();
        if (criteria.getMinPrice() != null) {
            range.put("gte", criteria.getMinPrice());
        }
        if (criteria.getMaxPrice() != null) {
            range.put("lte", criteria.getMaxPrice());
        }
        if (!range.isEmpty()) {
            must.add(Map.of("key", "price", "range", range));
        }
        // 2. 只取候选编号，展示价格一律回源
        // must 各项同时成立才有资格进入前 12 名。索引状态可能滞后，候选还需业务层复核。
        JsonNode response = rest.post().uri("/collections/{name}/points/query", settings.getHouses())
                .body(Map.of("query", vector, "limit", 12, "filter", Map.of("must", must),
                        "with_payload", List.of("houseId"))).retrieve().body(JsonNode.class);
        List<Long> ids = new ArrayList<>();
        for (JsonNode point : response.path("result").path("points")) {
            long id = point.path("payload").path("houseId").asLong();
            if (id > 0) {
                ids.add(id);
            }
        }
        return ids;
    }

    private void match(List<Object> must, String key, String value) {
        if (value != null && !value.isBlank()) {
            must.add(Map.of("key", key, "match", Map.of("value", value)));
        }
    }

    private synchronized QdrantClient grpc() {
        if (client == null) {
            client = new QdrantClient(QdrantGrpcClient.newBuilder(settings.getHost(), settings.getGrpcPort(), false).build());
        }
        return client;
    }

    /** 关闭已经创建的通道。 */
    @PreDestroy
    public synchronized void close() {
        if (client != null) {
            client.close();
        }
    }
}
