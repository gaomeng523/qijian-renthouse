package com.meng.mengaiservice.monitor.domain.vo;

import lombok.Data;
import java.time.LocalDate;

/** 每日调用情况 */
@Data
public class DailyUsageVO {

    /** 统计日期 yyyy-MM-dd */
    private LocalDate day;

    /** 当日请求量 */
    private long requests;

    /** 当日 Token 数 */
    private long totalTokens;
}
