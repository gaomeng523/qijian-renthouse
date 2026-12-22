package com.meng.menghouseapi.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 新增或编辑房源请求 DTO
 */
@Data
public class HouseAddOrEditReqDTO {

    /**
     * 房源ID（为空表示新增，不为空表示编辑）
     */
    private Long id;

    /**
     * 房源标题
     */
    @NotBlank(message = "房源标题不能为空")
    private String title;

    /**
     * 城市ID（sys_region.id）
     */
    private Long cityId;

    /**
     * 城市名称
     */
    private String cityName;

    /**
     * 区县ID（sys_region.id）
     */
    private Long regionId;

    /**
     * 区县名称
     */
    private String regionName;

    /**
     * 小区名称
     */
    private String communityName;

    /**
     * 详细地址
     */
    @NotBlank(message = "详细地址不能为空")
    private String address;

    /**
     * 经度
     */
    private BigDecimal longitude;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * 月租金（元/月）
     */
    @NotNull(message = "月租金不能为空")
    @DecimalMin(value = "0.01", message = "月租金必须大于0")
    private BigDecimal price;

    /**
     * 面积（平方米）
     */
    private BigDecimal area;

    /**
     * 所在楼层
     */
    private Integer floor;

    /**
     * 总楼层
     */
    private Integer totalFloor;

    /**
     * 租房类型（字典键：rent_type_list）
     */
    @NotBlank(message = "租房类型不能为空")
    private String rentType;

    /**
     * 居室（字典键：room_num_list）
     */
    @NotBlank(message = "居室不能为空")
    private String roomNum;

    /**
     * 朝向（字典键：position_list）
     */
    @NotBlank(message = "朝向不能为空")
    private String position;

    /**
     * 房源标签字典键列表（room_tag_list）
     */
    private List<String> tags;

    /**
     * 房源设备字典键列表（device_list）
     */
    private List<String> devices;

    /**
     * 起租时长（字典键：rent_time）
     */
    private String rentTime;

    /**
     * 封面图 URL（若为空且 images 不为空，则取第一张）
     */
    private String coverImage;

    /**
     * 房源图片 URL 列表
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

    /**
     * 房东姓名
     */
    private String landlordName;

    /**
     * 联系电话
     */
    private String landlordPhone;

    /**
     * 状态：UP上架 DOWN下架 RENTING出租中（默认 UP）
     */
    private String status;
}
