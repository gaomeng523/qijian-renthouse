package com.meng.mengaiservice.sync.domain.vo;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** 房源向量索引状态 */
@Data
public class HouseIndexStatusVO {

    /** 上架房源统计数，房源服务不可用时为空 */
    private Long upCount;

    /** 向量点数，向量库不可用时为空 */
    private Long pointCount;

    /** 向量库 REST 连通状态 */
    private boolean qdrantOnline;

    /** 本实例最近一次成功同步时间，北京时间 yyyy-MM-dd HH:mm:ss，未同步为空 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastSyncTime;
}
