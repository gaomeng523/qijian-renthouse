package com.meng.mengaiservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** 对话与后台画像使用独立有界线程池。 */
@Configuration
public class AiExecutorConfig {

    /** 处理阻塞式业务查询和流式订阅。 */
    @Bean
    public ThreadPoolTaskExecutor aiStreamExecutor() {
        return executor("ai-stream-", 8, 32);
    }

    /** 隔离消息代理连接等待与画像提取。 */
    @Bean
    public ThreadPoolTaskExecutor aiProfileExecutor() {
        return executor("ai-profile-", 2, 256);
    }

    private ThreadPoolTaskExecutor executor(String name, int size, int capacity) {
        ThreadPoolTaskExecutor pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(size);
        pool.setMaxPoolSize(size);
        pool.setQueueCapacity(capacity);
        pool.setThreadNamePrefix(name);
        return pool;
    }
}
