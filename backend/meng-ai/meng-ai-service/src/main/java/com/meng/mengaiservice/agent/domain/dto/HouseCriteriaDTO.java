package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import org.springframework.ai.tool.annotation.ToolParam;
import java.math.BigDecimal;

/** 房源硬条件与语义偏好，空字段不限 */
@Data
public class HouseCriteriaDTO {

    /** 意向城市中文名称 */
    @ToolParam(required = false)
    private String cityName;

    /** 区县中文名称 */
    @ToolParam(required = false)
    private String regionName;

    /** 最低月租金，元 */
    @ToolParam(required = false)
    private BigDecimal minPrice;

    /** 最高月租金，元 */
    @ToolParam(required = false)
    private BigDecimal maxPrice;

    /** 居室字典键 one、two、three、four、more */
    @ToolParam(required = false)
    private String roomNum;

    /** 出租类型字典键 whole、shared 等 */
    @ToolParam(required = false)
    private String rentType;

    /** 软性需求，如近地铁、可做饭 */
    @ToolParam(required = false)
    private String semanticQuery;
}
