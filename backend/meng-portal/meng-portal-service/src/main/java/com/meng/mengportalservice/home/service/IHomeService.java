package com.meng.mengportalservice.home.service;

import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.mengadminapi.map.domain.dto.LocationReqDTO;
import com.meng.mengadminapi.map.domain.vo.RegionCityVo;
import com.meng.mengadminapi.map.domain.vo.RegionVO;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.menghouseapi.domain.dto.HouseSearchReqDTO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.mengportalservice.home.domain.vo.HomePageVO;

import java.util.List;
import java.util.Map;

/**
 * 门户首页服务接口
 */
public interface IHomeService {

    /**
     * 获取首页聚合数据（带二级缓存）
     */
    HomePageVO getHomePage(Long cityId, Integer limit);

    /**
     * 获取热门城市列表
     */
    List<RegionVO> getHotCities();

    /**
     * 获取首页筛选字典
     */
    Map<String, List<DictionaryDataDTO>> getFilterDicts();

    /**
     * 首页房源筛选分页查询
     */
    BasePageVO<HouseListItemVO> searchHouses(HouseSearchReqDTO reqDTO);

    /**
     * 根据经纬度定位当前城市
     */
    RegionCityVo locateCity(LocationReqDTO reqDTO);
}
