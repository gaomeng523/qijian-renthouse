package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 合同排雷输入，两种来源互斥 */
@Data
public class ReviewDTO {

    /** 本人合同会话编号，空则新建 */
    @Positive
    private Long sessionId;

    /** 本人租约编号，两个来源均空时自动选择 */
    @Positive
    private Long orderId;

    /** 外部条款原文，不超过 3000 字 */
    @Size(max = 3000)
    private String contractText;
}
