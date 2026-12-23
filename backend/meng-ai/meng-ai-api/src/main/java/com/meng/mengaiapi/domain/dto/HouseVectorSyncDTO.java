package com.meng.mengaiapi.domain.dto;

import lombok.Data;


/** 事务提交后的房源变更通知，消费时重新核验房态 */
@Data
public class HouseVectorSyncDTO {

    /** 房源编号 */
    private Long houseId;

    /** UPSERT 表示新增或覆盖，DELETE 表示移除 */
    private String operation;
}
