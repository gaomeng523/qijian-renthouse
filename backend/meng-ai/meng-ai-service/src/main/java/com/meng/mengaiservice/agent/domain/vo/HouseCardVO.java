package com.meng.mengaiservice.agent.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/** 实时核验后的房源推荐与对比卡 */
@Data
public class HouseCardVO {

    /** 房源编号 */
    private Long id;

    /** 房源标题 */
    private String title;

    /** 城市中文名 */
    private String cityName;

    /** 区县中文名 */
    private String regionName;

    /** 小区名称 */
    private String communityName;

    /** 封面地址，空时使用占位图 */
    private String coverImage;

    /** 实时月租，元 */
    private BigDecimal price;

    /** 建筑面积，平方米，空表示未知 */
    private BigDecimal area;

    /** 每平方米月租，元，面积无效时为空 */
    private BigDecimal unitPrice;

    /** 出租类型中文名称 */
    private String rentTypeText;

    /** 居室中文名称 */
    private String roomNumText;

    /** 朝向中文名称 */
    private String positionText;

    /** 所在楼层，空表示未知 */
    private Integer floor;

    /** 总楼层，空表示未知 */
    private Integer totalFloor;

    /** 中文特色标签，无则空数组 */
    private List<String> tags;

    /** 中文配套设备，无则空数组 */
    private List<String> devices;

    /** 相较其他对比房源非共有的设备，普通推荐为空数组 */
    private List<String> differentDevices;
}
