package com.meng.menghouseservice.house.mq;

import com.meng.mengaiapi.constants.AiMqConstants;
import com.meng.mengaiapi.domain.dto.HouseVectorSyncDTO;
import com.meng.menghouseapi.constants.HouseConstants;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** 提交后异步通知，队列拥塞或代理不可用时可通过管理端全量对齐。 */
@Slf4j
@Component
public class HouseVectorPublisher {

    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(512), runnable -> new Thread(runnable, "house-vector-publish"));

    @Resource
    private RabbitTemplate rabbitTemplate;

    /** 允许 AI 消费者首次启动前积压变更。 */
    @Bean
    public Queue houseVectorQueue() {
        return new Queue(AiMqConstants.HOUSE_VECTOR_QUEUE, true);
    }

    /** 异步提交房源编号及最新房态对应的操作。 */
    public void publish(Long houseId, String status) {
        HouseVectorSyncDTO message = new HouseVectorSyncDTO();
        message.setHouseId(houseId);
        message.setOperation(HouseConstants.STATUS_UP.equals(status) ? AiMqConstants.UPSERT : AiMqConstants.DELETE);
        try {
            executor.execute(() -> {
                try {
                    rabbitTemplate.convertAndSend(AiMqConstants.HOUSE_VECTOR_QUEUE, message);
                } catch (RuntimeException e) {
                    log.warn("发送向量变更失败 houseId={}", houseId, e);
                }
            });
        } catch (RuntimeException e) {
            log.warn("向量变更任务提交失败 houseId={}", houseId, e);
        }
    }

    /** 停机后停止接受新任务。 */
    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}
