package com.meng.menghouseapi.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 房源列表项 VO（管理端和 C 端共用）
 */
@Data
public class HouseListItemVO {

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

    private String rentTypeName;

    private String roomNum;

    private String roomNumName;

    private String position;

    private String positionName;

    private List<String> tags;

    private List<String> tagNames;

    private String rentTime;

    private String rentTimeName;

    private String coverImage;

    private String landlordName;

    private String landlordPhone;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
