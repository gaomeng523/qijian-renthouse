package com.meng.mengaiservice.monitor.service;

import com.meng.mengaiservice.monitor.domain.entity.InvocationLog;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import lombok.Getter;
import org.springframework.ai.chat.model.ChatResponse;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 记录单次 AI 调用的耗时、工具执行情况与各类 Token 用量，通过本轮上下文跨线程传递。
 * 对流式对话，首字延迟（TTFT）从创建本对象算到 ChatTurn 首次发送非空文本 delta 后取样。
 * 此前的检索和工具等待计入耗时，元数据、状态帧和卡片不会触发取样，也不计客户端渲染时间。
 */
@Getter
public class InvocationTrace {

    private final InvocationLog row = new InvocationLog();
    // nanoTime 用于同一 JVM 内计算时间差，不能当作可展示的日期时间。
    private final long started = System.nanoTime();
    private int toolCount;
    private int embeddingTokens;
    private int rerankTokens;

    /** 累计查询向量的输入用量。 */
    public void addEmbedding(int tokens) {
        embeddingTokens += tokens;
        row.setPromptTokens(row.getPromptTokens() + tokens);
        row.setTotalTokens(row.getTotalTokens() + tokens);
    }

    /** 累计重排模型的输入用量。 */
    public void addRerank(int tokens) {
        rerankTokens += tokens;
        row.setPromptTokens(row.getPromptTokens() + tokens);
        row.setTotalTokens(row.getTotalTokens() + tokens);
    }

    /** 绑定服务端确认的调用人及场景。 */
    public InvocationTrace(String scene, Long userId, Long sessionId) {
        row.setTraceId(UUID.randomUUID().toString());
        row.setScene(scene);
        row.setUserId(userId);
        row.setSessionId(sessionId);
        row.setModelName("local");
    }

    /** 距请求开始的耗时，毫秒。 */
    public int elapsed() {
        return (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
    }

    /** 流式响应的用量为累计值，忽略中间空帧。 */
    public void usage(ChatResponse response) {
        var usage = response.getMetadata().getUsage();
        if (usage != null && usage.getTotalTokens() != null && usage.getTotalTokens() > 0) {
            // 流式用量是累计快照，逐帧相加会重复计费。覆盖对话用量时要补回独立累计的向量和重排用量。
            row.setPromptTokens(usage.getPromptTokens() + embeddingTokens + rerankTokens);
            row.setCompletionTokens(usage.getCompletionTokens());
            row.setTotalTokens(usage.getTotalTokens() + embeddingTokens + rerankTokens);
        }
    }

    /** 记录每个工具的结果，限制单轮模型工具调用次数。 */
    public synchronized <T> T tool(String name, Supplier<T> operation) {
        if (++toolCount > 8) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        boolean success = false;
        try {
            T value = operation.get();
            success = true;
            return value;
        } finally {
            // finally 在正常返回和异常退出时都会执行，失败工具名前加 !，供监控汇总失败次数。
            String list = row.getToolsCalled();
            row.setToolsCalled(list + (list.isEmpty() ? "" : ",") + (success ? "" : "!") + name);
        }
    }

    /** 只接受调用方提供的固定降级原因。 */
    public void fallback(String reason) {
        row.setStatus("FALLBACK");
        row.setErrorMsg(reason);
    }

    /** 仅保存异常类型，避免泄露合同或个人数据。 */
    public void fail(Throwable error) {
        row.setStatus("ERROR");
        row.setErrorMsg(error.getClass().getSimpleName());
    }
}
