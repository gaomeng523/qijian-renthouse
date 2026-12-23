package com.meng.mengaiservice.config;

import com.meng.mengcommondomain.exception.ServiceException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingRequest;

import java.util.List;
import java.util.function.IntConsumer;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 封装百炼的 OpenAI 兼容协议，分别按需创建对话 ChatClient 与向量 EmbeddingModel。
 * 构造时只读取配置，首次使用某项能力才检查密钥，让无密钥实例仍可执行本地导购和关键词检索。
 */
@Component
public class DashScopeModels {

    private final AiProperties.Dashscope settings;
    private OpenAiEmbeddingModel embeddingModel;
    private ChatClient chatClient;

    /** 仅保存配置，不在启动阶段发起网络请求。 */
    public DashScopeModels(AiProperties properties) {
        settings = properties.getDashscope();
    }

    /** 返回支持工具与流式对话的百炼 ChatClient。 */
    public synchronized ChatClient chat() {
        // 同步方法让并发首请求复用同一实例，锁只覆盖获取客户端的过程，实际对话在返回后进行。
        if (chatClient == null) {
            chatClient = ChatClient.create(OpenAiChatModel.builder()
                    .openAiApi(api(150000))
                    .retryTemplate(RetryTemplate.builder().maxAttempts(1).build())
                    // 流式请求显式开启用量返回，供调用方从响应元数据读取实际 Token 数。
                    .defaultOptions(OpenAiChatOptions.builder().model(settings.getChatModel()).streamUsage(true).build())
                    .build());
        }
        return chatClient;
    }

    /** 生成与集合维度一致的向量，失败时由业务层选择降级方式。 */
    public float[] embed(String text) {
        return embed(text, tokens -> { });
    }

    /** 返回查询向量，按供应商返回的实际用量计入本次调用。 */
    public float[] embed(String text, IntConsumer usage) {
        try {
            // 1. 保留完整响应，直接取向量数组会丢掉供应商报告的用量。
            var response = embedding().call(new EmbeddingRequest(List.of(text), null));
            var reported = response.getMetadata().getUsage();
            if (reported != null && reported.getTotalTokens() != null) {
                // IntConsumer 接收一个 int，无需模型层依赖监控对象。未传回调的重载用空操作忽略计量。
                usage.accept(reported.getTotalTokens());
            }
            // 2. 用量已发生，先上报再检查输出维度，避免把不匹配的向量送入集合。
            float[] vector = response.getResult().getOutput();
            if (vector.length != settings.getDimensions()) {
                throw new ServiceException("百炼向量维度与集合配置不一致");
            }
            return vector;
        } catch (ServiceException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ServiceException("百炼向量服务暂不可用");
        }
    }

    private synchronized OpenAiEmbeddingModel embedding() {
        if (embeddingModel == null) {
            embeddingModel = new OpenAiEmbeddingModel(api(8000), MetadataMode.NONE,
                    OpenAiEmbeddingOptions.builder().model(settings.getEmbeddingModel())
                            .dimensions(settings.getDimensions()).build(),
                    RetryTemplate.builder().maxAttempts(1).build());
        }
        return embeddingModel;
    }

    private OpenAiApi api(int timeout) {
        if (!settings.configured()) {
            throw new ServiceException("未配置 DASHSCOPE_API_KEY，模型服务不可用");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(timeout);
        return OpenAiApi.builder().apiKey(settings.getApiKey()).baseUrl(settings.getBaseUrl())
                // 配置中的基地址已经包含 /v1，显式指定相对路径可避免重复拼接版本号。
                .completionsPath("/chat/completions").embeddingsPath("/embeddings")
                .restClientBuilder(RestClient.builder().requestFactory(factory)).build();
    }
}
