package com.meng.mengmstemplateservice;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 启动类
 */
@Slf4j
@MapperScan("com.meng.**.mapper")
@SpringBootApplication
public class MengMstemplateServiceApplication {

    /**
     * 主函数
     * @param args 入参
     */
    public static void main(String[] args) {
        SpringApplication.run(MengMstemplateServiceApplication.class, args);
    }
}
