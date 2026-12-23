package com.meng.mengaiservice.monitor.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** AI 调用审计，禁止记录原始令牌、联系电话和提示词 */
@Data
@TableName("ai_invocation_log")
public class InvocationLog {

    /** 审计编号 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 唯一追踪号 */
    private String traceId;

    /** 会话编号，非会话请求为空 */
    private Long sessionId;

    /** 调用人编号，0 表示访客 */
    private Long userId;

    /** CHAT_GUIDE、CONTRACT_RAG、PROFILE_EXTRACT 或 RAG_DEBUG */
    private String scene;

    /** 实际请求模型或本地规则名称 */
    private String modelName;

    /** 输入 Token 数 */
    private int promptTokens;

    /** 输出 Token 数 */
    private int completionTokens;

    /** 合计 Token 数 */
    private int totalTokens;

    /** 模型估算费用，人民币元 */
    private BigDecimal estimatedCost;

    /** 首个文字事件耗时，毫秒，非流式为空 */
    private Integer ttftMs;

    /** 总耗时，毫秒 */
    private int totalLatencyMs;

    /** 按调用顺序逗号分隔，感叹号前缀表示失败 */
    private String toolsCalled = "";

    /** 实际引用切片数 */
    private int ragHitCount;

    /** SUCCESS 正常，FALLBACK 降级，ERROR 失败 */
    private String status = "SUCCESS";

    /** 脱敏错误摘要，成功为空 */
    private String errorMsg = "";

    /** 记录时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
