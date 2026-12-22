package com.meng.mengchatservice;

import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

/**
 * 在线咨询微服务启动类
 */
@Slf4j
@MapperScan("com.meng.**.mapper")
@EnableFeignClients(basePackages = {"com.meng.**.feign"})
@SpringBootApplication
public class MengChatServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MengChatServiceApplication.class, args);
        log.info("在线咨询服务启动成功 (WebSocket: /ws/chat)");
    }

    @Bean
    public PaginationInnerInterceptor paginationInterceptor() {
        return new PaginationInnerInterceptor();
    }
}
