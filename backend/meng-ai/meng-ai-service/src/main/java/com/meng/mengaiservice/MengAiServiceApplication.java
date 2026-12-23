package com.meng.mengaiservice;

import com.meng.mengadminapi.appuser.feign.AppUserFeignClient;
import com.meng.mengchatapi.feign.ChatHandoffFeignClient;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** 栖间 AI 服务，沿用 Servlet 容器与公共登录组件。 */
@MapperScan("com.meng.mengaiservice.**.mapper")
@EnableFeignClients(clients = {HouseFeignClient.class, OrderAgentFeignClient.class,
        ChatHandoffFeignClient.class, AppUserFeignClient.class})
@SpringBootApplication
public class MengAiServiceApplication {

    /** 启动服务，外部模型及向量库按需访问。 */
    public static void main(String[] args) {
        SpringApplication.run(MengAiServiceApplication.class, args);
    }
}
