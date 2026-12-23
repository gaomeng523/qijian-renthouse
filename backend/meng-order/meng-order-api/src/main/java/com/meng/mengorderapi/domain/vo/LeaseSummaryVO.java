package com.meng.mengorderapi.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 本人租约摘要，供合同条款核对 */
@Data
public class LeaseSummaryVO {

    /** 租约编号 */
    private Long id;

    /** 订单号 */
    private String orderNo;

    /** 房源编号 */
    private Long houseId;

    /** 签约时房源标题 */
    private String houseTitle;

    /** 月租金，元 */
    private BigDecimal monthlyRent;

    /** 押金，元 */
    private BigDecimal deposit;

    /** 租期，月 */
    private Integer leaseMonths;

    /** 起租日 yyyy-MM-dd */
    private LocalDate startDate;

    /** 到期日 yyyy-MM-dd */
    private LocalDate endDate;

    /** ACTIVE 生效中，PENDING_PAY 待支付 */
    private String status;

    /** 电子租约备注，空表示无补充条款 */
    private String contractRemark;
}
