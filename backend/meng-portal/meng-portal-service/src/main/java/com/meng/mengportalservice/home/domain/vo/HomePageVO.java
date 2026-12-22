package com.meng.mengportalservice.home.domain.vo;

import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.mengadminapi.map.domain.vo.RegionVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 首页聚合数据 VO
 */
@Data
public class HomePageVO {

    /**
     * 当前选中的城市ID（为空表示全国）
     */
    private Long cityId;

    /**
     * 当前城市上架房源总数
     */
    private Long cityHouseCount;

    /**
     * 热门城市列表
     */
    private List<RegionVO> hotCities;

    /**
     * 首页筛选字典（租金区间、租房类型、居室、朝向、标签）
     */
    private Map<String, List<DictionaryDataDTO>> dictOptions;

    /**
     * 推荐/最新上架房源列表
     */
    private List<HouseListItemVO> recommendHouses;
}
