package com.meng.menghouseapi.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 房源基础信息 DTO（供微服务内部 Feign 调用）
 */
@Data
public class HouseInfoDTO {

    private Long id;

    private String title;

    private Long cityId;

    private String cityName;

    private Long regionId;

    private String regionName;

    private String communityName;

    private String address;

    private BigDecimal price;

    private BigDecimal area;

    private String rentType;

    private String rentTypeName;

    private String roomNum;

    private String roomNumName;

    private String position;

    private String coverImage;

    private Long landlordId;

    private String landlordName;

    private String landlordPhone;

    private String status;
}
