package com.meng.menghouseapi.domain.dto;

import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * C端房源筛选分页查询 DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HouseSearchReqDTO extends BasePageReqDTO {

    /**
     * 城市ID（sys_region.id）
     */
    private Long cityId;

    /**
     * 区县ID（sys_region.id）
     */
    private Long regionId;

    /** 城市中文名称，空表示不限。 */
    private String cityName;

    /** 区县中文名称，空表示不限。 */
    private String regionName;

    /**
     * 搜索关键词（匹配标题/小区/地址）
     */
    private String keyword;

    /**
     * 租金区间字典键（rent_range_list: range_1 ~ range_6）
     */
    private String rentRange;

    /**
     * 自定义最低月租金
     */
    private BigDecimal minPrice;

    /**
     * 自定义最高月租金
     */
    private BigDecimal maxPrice;

    /**
     * 租房类型（rent_type_list）
     */
    private String rentType;

    /**
     * 居室（room_num_list）
     */
    private String roomNum;

    /**
     * 朝向（position_list）
     */
    private String position;

    /**
     * 房源标签列表（room_tag_list）
     */
    private List<String> tags;

    /**
     * 排序方式：default / price_asc / price_desc / area_desc / newest
     */
    private String sortBy;
}
