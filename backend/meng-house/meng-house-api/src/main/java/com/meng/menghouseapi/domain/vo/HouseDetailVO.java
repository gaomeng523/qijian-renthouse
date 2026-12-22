package com.meng.menghouseapi.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 房源详情 VO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HouseDetailVO extends HouseListItemVO {

    /**
     * 房源设备字典键列表
     */
    private List<String> devices;

    /**
     * 房源设备中文名称列表
     */
    private List<String> deviceNames;

    /**
     * 房源图片列表（按 sort 升序）
     */
    private List<String> images;

    /**
     * 房源描述
     */
    private String description;

    /**
     * 房东/发布人 ID
     */
    private Long landlordId;
}
