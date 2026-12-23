package com.meng.mengaiservice.sync.mq;

import com.meng.mengaiapi.constants.AiMqConstants;
import com.meng.mengaiapi.domain.dto.HouseVectorSyncDTO;
import com.meng.mengaiservice.sync.service.IHouseVectorIndexService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 将 MQ 通知当作重新核对房态的触发信号。上下架消息可能乱序或重复，
 * 消费时只转交房源编号，由索引服务按当前上架快照决定写入或删除，失败时可通过全量重建补偿。
 */
@Slf4j
@Component
public class HouseVectorSyncConsumer {

    @Resource
    private IHouseVectorIndexService indexService;

    /** 消费合法通知，失败记录房源编号供重建补偿，避免无限重投。 */
    @RabbitListener(queuesToDeclare = @Queue(value = AiMqConstants.HOUSE_VECTOR_QUEUE, durable = "true"))
    public void consume(HouseVectorSyncDTO message) {
        // 1. 操作码只用来筛除无效消息。
        if (message.getHouseId() == null || message.getHouseId() <= 0
                || !(AiMqConstants.UPSERT.equals(message.getOperation()) || AiMqConstants.DELETE.equals(message.getOperation()))) {
            log.warn("忽略非法房源向量消息");
            return;
        }
        try {
            // 2. 即使收到 DELETE 也要回查，避免迟到的下架通知删掉已重新上架的房源。
            indexService.sync(message.getHouseId());
        } catch (RuntimeException e) {
            log.warn("房源增量同步失败，请全量补偿 houseId={} 原因={}", message.getHouseId(), e.getClass().getSimpleName());
        }
    }
}
