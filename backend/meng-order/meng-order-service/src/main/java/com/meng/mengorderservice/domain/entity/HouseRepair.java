package com.meng.mengorderservice.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("house_repair")
public class HouseRepair {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String userName;

    private Long houseId;

    private Long orderId;

    private String type;

    private String title;

    private String content;

    private String images;

    private String status;

    private String handleRemark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
