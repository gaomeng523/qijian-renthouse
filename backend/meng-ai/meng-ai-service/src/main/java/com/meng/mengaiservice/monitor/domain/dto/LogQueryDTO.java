package com.meng.mengaiservice.monitor.domain.dto;

import lombok.Data;
import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import jakarta.validation.constraints.Size;
import lombok.EqualsAndHashCode;

/** 调用流水查询，空值表示不限 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LogQueryDTO extends BasePageReqDTO {

    /** 调用场景枚举 */
    private String scene;

    /** SUCCESS、FALLBACK 或 ERROR */
    private String status;

    /** 调用人编号，0 为访客 */
    private Long userId;

    /** 追踪号、模型、工具或错误关键词，最长 100 字 */
    @Size(max = 100)
    private String keyword;
}
