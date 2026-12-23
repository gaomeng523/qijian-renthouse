package com.meng.mengchatapi.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** AI 导购转人工请求 */
@Data
public class ChatHandoffDTO {

    /** 登录租客编号，必须与令牌一致 */
    @NotNull @Positive
    private Long userId;

    /** 接待账号编号，空则自动分配 */
    @Positive
    private Long targetId;

    /** 关联房源编号，空则普通咨询 */
    @Positive
    private Long houseId;

    /** 租客诉求摘要，最多 120 字 */
    @NotBlank @Size(max = 120)
    private String summary;
}
