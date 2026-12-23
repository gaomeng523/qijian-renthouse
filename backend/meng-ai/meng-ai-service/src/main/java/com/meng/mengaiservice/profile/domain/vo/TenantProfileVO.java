package com.meng.mengaiservice.profile.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** 登录租客的导购需求画像 */
@Data
public class TenantProfileVO {

    /** 租客编号 */
    private Long userId;

    /** 最低月租预算，元，空表示未知 */
    private BigDecimal budgetMin;

    /** 最高月租预算，元，空表示未知 */
    private BigDecimal budgetMax;

    /** 意向区域，逗号分隔，空表示未知 */
    private String preferredRegions;

    /** 居室字典键，空表示未知 */
    private String preferredRoomNum;

    /** 整租 whole 或合租 shared，空表示未知 */
    private String rentType;

    /** 设施偏好中文标签，逗号分隔，空表示未知 */
    private String featureTags;

    /** HIGH 高、MEDIUM 中、LOW 低 */
    private String intentLevel;

    /** 跟进建议，无信息时为空 */
    private String aiSummary;

    /** 最近提取时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
