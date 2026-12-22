package com.meng.mengchatservice.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengchatapi.domain.dto.ChatSendMsgReqDTO;
import com.meng.mengchatapi.domain.vo.ChatMessageVO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.service.IChatService;
import com.meng.mengcommonsecurity.service.TokenService;
import com.meng.mengcommonsecurity.utils.SecurityUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 在线咨询 WebSocket 处理器
 *
 * 连接时通过 Authorization 请求头携带 Bearer 令牌：
 *   直连：ws://localhost:18086/ws/chat
 *   网关：ws://localhost:18080/chat/ws/chat
 *
 * 客户端发送消息格式（JSON）：
 *   心跳：{"type":"PING"}
 *   聊天：{"type":"CHAT","receiverId":10000002,"houseId":20000001,"msgType":"TEXT","content":"你好，这套房子还能看吗？"}
 */
@Slf4j
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final String ATTR_USER = "chatUser";

    @Resource
    private TokenService tokenService;

    @Resource
    private ChatSessionManager sessionManager;

    @Resource
    private IChatService chatService;

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String token = SecurityUtil.replaceTokenPrefix(session.getHandshakeHeaders().getFirst("Authorization"));
        var login = tokenService.getLoginUser(token);
        if (login == null) {
            sendPacket(session, "ERROR", "请先登录");
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        ChatUser user = ChatUser.of(login);
        session.getAttributes().put(ATTR_USER, user);
        sessionManager.addSession(user.key(), session);
        sendPacket(session, "CONNECTED", Map.of("userId", user.id(), "userFrom", user.from(), "message", "WebSocket 连接成功"));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        ChatUser sender = (ChatUser) session.getAttributes().get(ATTR_USER);
        String payload = message.getPayload();
        try {
            JsonNode root = objectMapper.readTree(payload);
            String type = root.has("type") ? root.get("type").asText("CHAT").toUpperCase() : "CHAT";

            if ("PING".equals(type)) {
                sendPacket(session, "PONG", System.currentTimeMillis());
                return;
            }

            if ("CHAT".equals(type)) {
                ChatSendMsgReqDTO reqDTO = new ChatSendMsgReqDTO();
                reqDTO.setSenderId(sender.id());
                reqDTO.setSessionId(getLongOrNull(root, "sessionId"));
                reqDTO.setSenderName(getTextOrDefault(root, "senderName", ""));
                reqDTO.setReceiverId(getLongOrNull(root, "receiverId"));
                reqDTO.setReceiverName(getTextOrDefault(root, "receiverName", ""));
                reqDTO.setHouseId(getLongOrNull(root, "houseId"));
                reqDTO.setMsgType(getTextOrDefault(root, "msgType", "TEXT"));
                reqDTO.setContent(getTextOrDefault(root, "content", ""));

                if (reqDTO.getReceiverId() == null || reqDTO.getContent().isBlank()) {
                    sendPacket(session, "ERROR", "receiverId 和 content 不能为空");
                    return;
                }

                ChatMessageVO saved = chatService.sendMessageAndPush(reqDTO, sender);
                sendPacket(session, "ACK", saved);
                return;
            }

            sendPacket(session, "ERROR", "不支持的消息类型: " + type);
        } catch (Exception e) {
            log.warn("[WebSocket] 处理消息失败 user={}, err={}", sender, e.getMessage());
            sendPacket(session, "ERROR", "消息处理失败: " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        ChatUser user = (ChatUser) session.getAttributes().get(ATTR_USER);
        if (user != null) {
            sessionManager.removeSession(user.key(), session);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        ChatUser user = (ChatUser) session.getAttributes().get(ATTR_USER);
        log.warn("[WebSocket] 传输异常 user={}, err={}", user, exception.getMessage());
        if (user != null) {
            sessionManager.removeSession(user.key(), session);
        }
    }

    private Long getLongOrNull(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull() ? node.get(field).asLong() : null;
    }

    private String getTextOrDefault(JsonNode node, String field, String defaultVal) {
        return node.has(field) && !node.get(field).isNull() ? node.get(field).asText() : defaultVal;
    }

    private void sendPacket(WebSocketSession session, String type, Object data) {
        try {
            Map<String, Object> packet = new LinkedHashMap<>();
            packet.put("type", type);
            packet.put("data", data);
            sessionManager.sendToSession(session, objectMapper.writeValueAsString(packet));
        } catch (Exception e) {
            log.warn("[WebSocket] 发送响应包失败: {}", e.getMessage());
        }
    }
}
