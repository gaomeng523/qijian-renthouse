package com.meng.mengorderservice.controller;

import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.Mockito.when;

/** 独立 MySQL 库验证订单契约、真实 SQL 与账号隔离，合成数据随事务回滚。 */
@EnabledIfSystemProperty(named = "ai.test.mysql.port", matches = "[1-9][0-9]{4}")
@EnabledIfSystemProperty(named = "ai.test.redis.port", matches = "[1-9][0-9]{4}")
@SpringBootTest(properties = {
        "spring.data.redis.host=127.0.0.1", "spring.data.redis.port=${ai.test.redis.port}",
        "spring.cloud.nacos.config.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${ai.test.mysql.port}/renthousejava_dev",
        "spring.datasource.username=root", "spring.datasource.password="
})
@Transactional
@AutoConfigureMockMvc
class OrderAgentMysqlIT {

    private final String header = UUID.randomUUID().toString();
    private final LoginUserDTO user = new LoginUserDTO();

    @MockBean
    private TokenService tokens;

    @MockBean
    private NotificationHelper notifications;

    @Resource
    private MockMvc mvc;

    @Resource
    private JdbcTemplate jdbc;

    @BeforeEach
    void tenant() {
        user.setUserId(101L);
        user.setUserFrom("app");
        when(tokens.getLoginUser()).thenReturn(user);
    }

    @Test
    void rejectsDifferentUserAndSameIdAdmin() throws Exception {
        mvc.perform(get("/internal/agent/leases").header("Authorization", header).param("userId", "102"))
                .andExpect(jsonPath("$.code").value(403000));
        user.setUserFrom("sys");
        mvc.perform(get("/internal/agent/leases").header("Authorization", header).param("userId", "101"))
                .andExpect(jsonPath("$.code").value(403000));
    }

    @Test
    void restrictsTenantAndLeaseState() throws Exception {
        String insert = "INSERT INTO rental_order (order_no,house_id,tenant_id,monthly_rent,total_amount,"
                + "start_date,end_date,status) VALUES (?,1,?,3200,6400,CURDATE(),CURDATE(),?)";
        jdbc.update(insert, "one", 101, "ACTIVE");
        jdbc.update(insert, "two", 102, "ACTIVE");
        jdbc.update(insert, "three", 101, "CANCELLED");
        jdbc.update(insert, "four", 101, "PENDING_PAY");
        mvc.perform(get("/internal/agent/leases").header("Authorization", header).param("userId", "101"))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].orderNo").value("four"))
                .andExpect(jsonPath("$.data[1].orderNo").value("one"));
    }

    @Test
    void checksAvailabilityAndPreventsDoubleBooking() throws Exception {
        jdbc.update("INSERT INTO app_user (id) VALUES (101)");
        jdbc.update("INSERT INTO house (id,title,price) VALUES (11,'A',3200),(12,'B',3500)");
        String time = LocalDateTime.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String body = """
                {"userId":101,"houseId":11,"appointTime":"%s"}
                """.formatted(time);
        mvc.perform(post("/internal/agent/appointment").header("Authorization", header)
                        .contentType("application/json").content(body))
                .andExpect(jsonPath("$.code").value(200000));
        mvc.perform(post("/internal/agent/availability").header("Authorization", header)
                        .contentType("application/json").content(body.replace("appointTime", "startTime")))
                .andExpect(jsonPath("$.data.houseConflict").value(true))
                .andExpect(jsonPath("$.data.userConflict").value(true));
        mvc.perform(post("/internal/agent/appointment").header("Authorization", header)
                        .contentType("application/json").content(body.replace(":11,", ":12,")))
                .andExpect(jsonPath("$.code").value(409001));
    }
}
