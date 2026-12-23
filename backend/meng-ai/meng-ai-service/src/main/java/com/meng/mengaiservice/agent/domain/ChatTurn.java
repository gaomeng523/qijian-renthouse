package com.meng.mengaiservice.agent.domain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.agent.domain.vo.MessageVO;
import com.meng.mengaiservice.agent.service.IAiSessionService;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.meng.mengcommondomain.exception.ServiceException;
import lombok.Getter;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** 每次请求单独创建的事件通道与回复快照，工具只使用服务端绑定身份。 */
@Getter
public class ChatTurn {

    private final TenantContext tenant;
    private final InvocationTrace trace;
    private final MessageVO message;
    private final SseEmitter emitter;
    private final ObjectMapper json;
    private final IAiSessionService sessions;
    private final Map<String, Object> cards = new LinkedHashMap<>();
    private final StringBuilder content = new StringBuilder();
    private volatile boolean closed;

    /** 绑定异步任务的请求级状态与连接生命周期。 */
    public ChatTurn(TenantContext tenant, InvocationTrace trace, MessageVO message,
                    SseEmitter emitter, ObjectMapper json, IAiSessionService sessions) {
        this.tenant = tenant;
        this.trace = trace;
        this.message = message;
        this.emitter = emitter;
        this.json = json;
        this.sessions = sessions;
        emitter.onCompletion(() -> closed = true);
        emitter.onTimeout(() -> closed = true);
        emitter.onError(error -> closed = true);
    }

    /** 按 JSON 数据帧发送事件，断开后立即停止写入。 */
    public synchronized void send(String event, Object data) {
        if (closed) {
            throw new ServiceException("连接已关闭");
        }
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            closed = true;
            throw new ServiceException("连接已关闭");
        }
    }

    /** 保存卡片，确认卡必须在可见前完成数据库关联。 */
    public synchronized void card(String event, Object data) {
        cards.put(event, data);
        if ("action_confirm".equals(event)) {
            save(false);
        }
        send(event, data);
    }

    /** 记录首字耗时并拼接本轮回复。 */
    public synchronized void delta(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        send("delta", Map.of("content", text));
        if (content.isEmpty()) {
            trace.getRow().setTtftMs(trace.elapsed());
        }
        content.append(text);
    }

    /** 登录租客持久化回复，访客跳过。 */
    public synchronized void save(boolean complete) {
        if (tenant.getUserId() == 0 || message.getId() == null) {
            return;
        }
        try {
            message.setContent(content.toString());
            message.setCardsJson(cards.isEmpty() ? null : json.writeValueAsString(cards));
            sessions.save(message, tenant.getUserId(), complete);
        } catch (JsonProcessingException e) {
            throw new ServiceException("卡片保存失败");
        }
    }
}
