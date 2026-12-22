package com.meng.mengportalservice;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 
 */
@Slf4j
@MapperScan("com.meng.**.mapper")
@EnableFeignClients(basePackages = {"com.meng.**.feign"})
@SpringBootApplication
public class MengPortalServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MengPortalServiceApplication.class, args);
        log.info("门户服务启动成功");
    }
}