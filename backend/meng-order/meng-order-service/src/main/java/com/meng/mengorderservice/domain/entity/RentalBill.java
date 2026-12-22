package com.meng.mengorderservice.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("rental_bill")
public class RentalBill {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String orderNo;

    private Long houseId;

    private Long tenantId;

    private Integer periodNo;

    private String billTitle;

    private BigDecimal amount;

    private LocalDate dueDate;

    private String status;

    private LocalDateTime payTime;

    private LocalDateTime createTime;
}
