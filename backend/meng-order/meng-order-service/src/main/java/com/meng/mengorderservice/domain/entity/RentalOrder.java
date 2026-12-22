package com.meng.mengorderservice.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("rental_order")
public class RentalOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long houseId;

    private String houseTitle;

    private String houseAddress;

    private Long tenantId;

    private String tenantName;

    private String tenantPhone;

    private Long landlordId;

    private BigDecimal monthlyRent;

    private BigDecimal deposit;

    private Integer leaseMonths;

    private BigDecimal totalAmount;

    private LocalDate startDate;

    private LocalDate endDate;

    private String status;

    private LocalDateTime payTime;

    private LocalDateTime terminateTime;

    private String contractRemark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
