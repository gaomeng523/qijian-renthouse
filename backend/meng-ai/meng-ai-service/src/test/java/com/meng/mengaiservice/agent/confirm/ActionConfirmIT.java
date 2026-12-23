package com.meng.mengaiservice.agent.confirm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.agent.domain.dto.AppointmentDraftDTO;
import com.meng.mengcommondomain.exception.ServiceException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.*;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.*;

/** 仅连接显式指定的独立 Redis，运行真实原子脚本。 */
@EnabledIfSystemProperty(named = "ai.test.redis.port", matches = "[1-9][0-9]{4}")
class ActionConfirmIT {

    private final ActionConfirmManager manager = new ActionConfirmManager();
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private String token;

    @BeforeEach
    void setUp() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.getInteger("ai.test.redis.port"));
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        ReflectionTestUtils.setField(manager, "redis", redis);
        ReflectionTestUtils.setField(manager, "json", new ObjectMapper().findAndRegisterModules());
        AppointmentDraftDTO draft = new AppointmentDraftDTO();
        draft.setUserId(12L);
        token = manager.issue(draft);
    }

    @AfterEach
    void close() {
        connection.destroy();
    }

    @Test
    void foreignTenantCannotConsume() {
        assertThatThrownBy(() -> manager.consume(token, 13L)).isInstanceOf(ServiceException.class);
        assertThat(manager.consume(token, 12L).getUserId()).isEqualTo(12L);
    }

    @Test
    void expires() throws Exception {
        String key = "ai:confirm:" + token;
        assertThat(redis.getExpire(key)).isBetween(590L, 600L);
        redis.expire(key, 5, TimeUnit.MILLISECONDS);
        Thread.sleep(60);
        assertThatThrownBy(() -> manager.consume(token, 12L)).isInstanceOf(ServiceException.class);
    }

    @Test
    void onlyOneConcurrentConsumerSucceeds() {
        long successes = IntStream.range(0, 16).parallel().filter(i -> {
            try {
                manager.consume(token, 12L);
                return true;
            } catch (ServiceException used) {
                return false;
            }
        }).count();
        assertThat(successes).isEqualTo(1);
    }
}
