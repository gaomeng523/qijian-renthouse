package com.meng.mengchatservice.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * Redis Pub/Sub 配置：支持多实例部署时跨节点 WebSocket 消息推送
 */
@Slf4j
@Configuration
public class ChatRedisConfig implements MessageListener {

    public static final String WS_DISPATCH_CHANNEL = "chat:ws:dispatch:v2";

    @Resource
    private ChatSessionManager sessionManager;

    @Resource
    private ObjectMapper objectMapper;

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory factory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener(this, new ChannelTopic(WS_DISPATCH_CHANNEL));
        return container;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            JsonNode node = objectMapper.readTree(body);
            if (!node.has("receiverKey") || !node.has("payload")) {
                return;
            }
            String receiverKey = node.get("receiverKey").asText();
            String payload = node.get("payload").asText();
            if (sessionManager.isOnlineLocal(receiverKey)) {
                boolean delivered = sessionManager.sendToUser(receiverKey, payload);
                log.info("[Redis Pub/Sub] 跨节点消息已投递 receiverKey={}, delivered={}", receiverKey, delivered);
            }
        } catch (Exception e) {
            log.warn("[Redis Pub/Sub] 处理跨节点消息失败: {}", e.getMessage());
        }
    }
}
