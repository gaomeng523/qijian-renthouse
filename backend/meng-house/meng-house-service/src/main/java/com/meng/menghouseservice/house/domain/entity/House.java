package com.meng.menghouseservice.house.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 房源信息表实体
 */
@Data
@TableName("house")
public class House {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private Long cityId;

    private String cityName;

    private Long regionId;

    private String regionName;

    private String communityName;

    private String address;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal price;

    private BigDecimal area;

    private Integer floor;

    private Integer totalFloor;

    private String rentType;

    private String roomNum;

    private String position;

    private String tags;

    private String devices;

    private String rentTime;

    private String coverImage;

    private String description;

    private Long landlordId;

    private String landlordName;

    private String landlordPhone;

    private String status;

    private Integer isDeleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
