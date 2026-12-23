package com.meng.mengaiservice.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;
import io.qdrant.client.grpc.Points;
import io.qdrant.client.grpc.PointsGrpc;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** 通过回环端点检查真实客户端的请求序列化、过滤条件与响应解析。 */
class QdrantStoreTest {

    @Test
    void grpcUsesConfiguredCollectionAndActiveFilter() throws Exception {
        String uuid = UUID.randomUUID().toString();
        AtomicReference<Points.QueryPoints> captured = new AtomicReference<>();
        Server server = NettyServerBuilder.forAddress(new InetSocketAddress("127.0.0.1", 0))
                .addService(new PointsGrpc.PointsImplBase() {
                    /** 模拟命中一个知识点。 */
                    @Override
                    public void query(Points.QueryPoints request, StreamObserver<Points.QueryResponse> response) {
                        captured.set(request);
                        response.onNext(Points.QueryResponse.newBuilder().addResult(Points.ScoredPoint.newBuilder()
                                .setId(Points.PointId.newBuilder().setUuid(uuid)).setScore(0.75f)).build());
                        response.onCompleted();
                    }
                }).build().start();
        AiProperties properties = new AiProperties();
        properties.getQdrant().setGrpcPort(server.getPort());
        QdrantStore store = new QdrantStore(properties);
        try {
            assertThat(store.searchKnowledge(new float[]{1, 0}, 10)).isEqualTo(Map.of(uuid, 0.75));
            assertThat(captured.get().getCollectionName()).isEqualTo("renthouse_knowledge");
            assertThat(captured.get().getLimit()).isEqualTo(10);
            assertThat(captured.get().getFilter().getMust(0).getField().getKey()).isEqualTo("status");
        } finally {
            store.close();
            server.shutdownNow();
        }
    }

    @Test
    void createsCosineCollectionAndWritesPoint() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ObjectMapper mapper = new ObjectMapper();
        Map<String, JsonNode> captured = new ConcurrentHashMap<>();
        server.createContext("/collections", exchange -> {
            boolean missing = exchange.getRequestMethod().equals("GET");
            String path = exchange.getRequestURI().getPath();
            if (!missing) {
                captured.put(path, mapper.readTree(exchange.getRequestBody()));
            }
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(missing ? 404 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            AiProperties properties = new AiProperties();
            properties.getQdrant().setRestPort(server.getAddress().getPort());
            QdrantStore store = new QdrantStore(properties);
            String collection = properties.getQdrant().getHouses();
            store.ensure(collection);
            store.upsert(collection, UUID.randomUUID().toString(), new float[1024], Map.of("houseId", 42));
            String path = "/collections/" + collection;
            assertThat(captured.get(path).at("/vectors/distance").asText()).isEqualTo("Cosine");
            assertThat(captured.get(path).at("/vectors/size").asInt()).isEqualTo(1024);
            assertThat(captured.get(path + "/points").at("/points/0/payload/houseId").asInt()).isEqualTo(42);
        } finally {
            server.stop(0);
        }
    }
}
