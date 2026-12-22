package com.meng.menghouseservice;

import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

/**
 * 房源管理微服务启动类
 */
@Slf4j
@MapperScan("com.meng.**.mapper")
@EnableFeignClients(basePackages = {"com.meng.**.feign"})
@SpringBootApplication
public class MengHouseServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MengHouseServiceApplication.class, args);
        log.info("房源管理服务启动成功");
    }

    /**
     * MyBatis-Plus 分页拦截器
     */
    @Bean
    public PaginationInnerInterceptor paginationInterceptor() {
        return new PaginationInnerInterceptor();
    }
}
