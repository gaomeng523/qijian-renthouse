package com.meng.mengportalservice.home.controller;

import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.mengadminapi.map.domain.dto.LocationReqDTO;
import com.meng.mengadminapi.map.domain.vo.RegionCityVo;
import com.meng.mengadminapi.map.domain.vo.RegionVO;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.menghouseapi.domain.dto.HouseSearchReqDTO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.mengportalservice.home.domain.vo.HomePageVO;
import com.meng.mengportalservice.home.service.IHomeService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 门户首页控制器（均为 C 端免登录接口）
 */
@RestController
@RequestMapping("/home/nologin")
public class HomeController {

    @Resource
    private IHomeService homeService;

    /**
     * 首页聚合数据（热门城市 + 当前城市上架房源数 + 筛选字典 + 推荐房源）
     */
    @GetMapping("/index")
    public R<HomePageVO> index(
            @RequestParam(value = "cityId", required = false) Long cityId,
            @RequestParam(value = "limit", required = false, defaultValue = "10") Integer limit) {
        return R.ok(homeService.getHomePage(cityId, limit));
    }

    /**
     * 获取热门城市列表
     */
    @GetMapping("/hot_cities")
    public R<List<RegionVO>> hotCities() {
        return R.ok(homeService.getHotCities());
    }

    /**
     * 获取首页筛选字典（租金范围、租房类型、居室、朝向、标签）
     */
    @GetMapping("/dicts")
    public R<Map<String, List<DictionaryDataDTO>>> dicts() {
        return R.ok(homeService.getFilterDicts());
    }

    /**
     * 首页房源筛选分页列表
     */
    @PostMapping("/houses")
    public R<BasePageVO<HouseListItemVO>> houses(@RequestBody @Validated HouseSearchReqDTO reqDTO) {
        return R.ok(homeService.searchHouses(reqDTO));
    }

    /**
     * 根据经纬度定位当前城市
     */
    @PostMapping("/locate_city")
    public R<RegionCityVo> locateCity(@RequestBody @Validated LocationReqDTO reqDTO) {
        return R.ok(homeService.locateCity(reqDTO));
    }
}
