package com.meng.mengaiservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 集中绑定 ai 前缀下的模型和向量库配置。对话与嵌入共用百炼 OpenAI 兼容地址，
 * 重排走独立的原生接口。密钥默认留空，业务入口可据此选择本地路径，日志和响应均应避开密钥。
 */
@Getter
@Component
@ConfigurationProperties("ai")
public class AiProperties {

    // 外层 final 固定子对象引用，Spring 通过 getter 取得实例，再调用内层 setter 绑定各项配置。
    private final Dashscope dashscope = new Dashscope();
    private final Qdrant qdrant = new Qdrant();

    /** 百炼兼容接口与原生重排接口。 */
    @Getter
    @Setter
    public static class Dashscope {
        private String apiKey = "";
        private String baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";
        private String chatModel = "qwen-plus";
        private String embeddingModel = "text-embedding-v3";
        // 模型请求和 Qdrant 集合校验共用此维度，调整配置不会自动转换已入库的向量。
        private int dimensions = 1024;
        private String rerankModel = "gte-rerank-v2";
        private String rerankUrl = "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank";

        /** 是否配置了非空密钥。 */
        public boolean configured() {
            // 这里只判断是否提供凭据，无法证明凭据有效或远端可达。
            return apiKey != null && !apiKey.isBlank();
        }
    }

    /** 本地 Qdrant 双端口与集合名称。 */
    @Getter
    @Setter
    public static class Qdrant {
        private String host = "127.0.0.1";
        private int grpcPort = 6334;
        private int restPort = 6333;
        private String houses = "renthouse_houses";
        private String knowledge = "renthouse_knowledge";
    }
}
