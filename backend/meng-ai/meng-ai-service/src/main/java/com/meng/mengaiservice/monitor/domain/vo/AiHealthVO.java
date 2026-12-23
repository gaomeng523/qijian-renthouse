package com.meng.mengaiservice.monitor.domain.vo;

import lombok.Data;


/** 服务及外部依赖状态 */
@Data
public class AiHealthVO {

    /** UP 正常，DEGRADED 仅部分能力可用 */
    private String status;

    /** 是否已配置百炼密钥，不验证余额 */
    private boolean apiKeyConfigured;

    /** 向量库 REST 探测是否成功 */
    private boolean qdrantOnline;
}
