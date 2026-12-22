package com.meng.mengorderservice;

import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

/**
 * 租房订单与互动业务微服务启动类
 */
@Slf4j
@MapperScan("com.meng.**.mapper")
@EnableFeignClients(basePackages = {"com.meng.**.feign"})
@SpringBootApplication
public class MengOrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MengOrderServiceApplication.class, args);
        log.info("租赁订单与互动服务启动成功 (port: 18087)");
    }

    @Bean
    public PaginationInnerInterceptor paginationInterceptor() {
        return new PaginationInnerInterceptor();
    }
}
