package com.meng.mengorderservice.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("house_appointment")
public class HouseAppointment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long houseId;

    private String houseTitle;

    private Long userId;

    private String userName;

    private String userPhone;

    private Long landlordId;

    private LocalDateTime appointTime;

    private String remark;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
