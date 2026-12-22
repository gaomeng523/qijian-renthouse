package com.meng.mengportalservice.home.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.benmanes.caffeine.cache.Cache;
import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.mengadminapi.config.feign.DictionaryFeignClient;
import com.meng.mengadminapi.map.domain.dto.LocationReqDTO;
import com.meng.mengadminapi.map.domain.vo.RegionCityVo;
import com.meng.mengadminapi.map.domain.vo.RegionVO;
import com.meng.mengadminapi.map.feign.MapFeignClient;
import com.meng.mengcommoncache.utils.CacheUtil;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseSearchReqDTO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengportalservice.home.domain.vo.HomePageVO;
import com.meng.mengportalservice.home.service.IHomeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 门户首页服务实现类
 */
@Slf4j
@Service
public class HomeServiceImpl implements IHomeService {

    private static final String CACHE_HOME_PREFIX = "portal:home:";
    private static final String CACHE_HOME_DICT_KEY = "portal:home:dicts";
    private static final long CACHE_HOME_TTL_MINUTES = 5L;
    private static final long CACHE_DICT_TTL_MINUTES = 60L;

    private static final List<String> HOME_DICT_TYPES = List.of(
            HouseConstants.DICT_RENT_RANGE,
            HouseConstants.DICT_RENT_TYPE,
            HouseConstants.DICT_ROOM_NUM,
            HouseConstants.DICT_POSITION,
            HouseConstants.DICT_ROOM_TAG
    );

    @Resource
    private MapFeignClient mapFeignClient;

    @Resource
    private DictionaryFeignClient dictionaryFeignClient;

    @Resource
    private HouseFeignClient houseFeignClient;

    @Resource
    private RedisService redisService;

    @Resource
    private Cache<String, Object> caffeineCache;

    @Override
    public HomePageVO getHomePage(Long cityId, Integer limit) {
        int pageSize = (limit == null || limit <= 0 || limit > 50) ? 10 : limit;
        String cacheKey = CACHE_HOME_PREFIX + (cityId != null ? cityId : "all") + ":" + pageSize;

        try {
            HomePageVO cached = CacheUtil.getL2Cache(
                    redisService, cacheKey, new TypeReference<HomePageVO>() {}, caffeineCache);
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取首页二级缓存失败, key={}, 回源聚合: {}", cacheKey, e.getMessage());
        }

        HomePageVO vo = new HomePageVO();
        vo.setCityId(cityId);
        vo.setHotCities(getHotCities());
        vo.setDictOptions(getFilterDicts());
        vo.setCityHouseCount(fetchCityHouseCount(cityId));

        HouseSearchReqDTO searchReq = new HouseSearchReqDTO();
        searchReq.setCityId(cityId);
        searchReq.setPageNo(1);
        searchReq.setPageSize(pageSize);
        searchReq.setSortBy("newest");
        BasePageVO<HouseListItemVO> housePage = searchHouses(searchReq);
        vo.setRecommendHouses(housePage != null && housePage.getList() != null
                ? housePage.getList()
                : new ArrayList<>());

        long ttlMinutes = CACHE_HOME_TTL_MINUTES + ThreadLocalRandom.current().nextInt(3);
        try {
            CacheUtil.setL2Cache(redisService, cacheKey, vo, caffeineCache, ttlMinutes, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入首页二级缓存失败, key={}: {}", cacheKey, e.getMessage());
        }
        return vo;
    }

    @Override
    public List<RegionVO> getHotCities() {
        try {
            R<List<RegionVO>> resp = mapFeignClient.getHotCityList();
            if (resp != null && resp.getData() != null) {
                return resp.getData();
            }
        } catch (Exception e) {
            log.warn("获取热门城市失败: {}", e.getMessage());
        }
        return new ArrayList<>();
    }

    @Override
    public Map<String, List<DictionaryDataDTO>> getFilterDicts() {
        try {
            Map<String, List<DictionaryDataDTO>> cached = CacheUtil.getL2Cache(
                    redisService,
                    CACHE_HOME_DICT_KEY,
                    new TypeReference<Map<String, List<DictionaryDataDTO>>>() {},
                    caffeineCache
            );
            if (cached != null && !cached.isEmpty()) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取首页筛选字典缓存失败: {}", e.getMessage());
        }

        try {
            Map<String, List<DictionaryDataDTO>> dictMap = dictionaryFeignClient.selectDictDataByTypes(HOME_DICT_TYPES);
            if (dictMap != null && !dictMap.isEmpty()) {
                try {
                    CacheUtil.setL2Cache(redisService, CACHE_HOME_DICT_KEY, dictMap,
                            caffeineCache, CACHE_DICT_TTL_MINUTES, TimeUnit.MINUTES);
                } catch (Exception e) {
                    log.warn("写入首页筛选字典缓存失败: {}", e.getMessage());
                }
                return dictMap;
            }
        } catch (Exception e) {
            log.warn("调用 meng-admin 获取首页筛选字典失败: {}", e.getMessage());
        }
        return new HashMap<>();
    }

    @Override
    public BasePageVO<HouseListItemVO> searchHouses(HouseSearchReqDTO reqDTO) {
        try {
            R<BasePageVO<HouseListItemVO>> resp = houseFeignClient.searchList(reqDTO);
            if (resp != null && resp.getCode() == ResultCode.SUCCESS.getCode() && resp.getData() != null) {
                return resp.getData();
            }
        } catch (Exception e) {
            log.warn("调用 meng-house 查询房源列表失败: {}", e.getMessage());
        }
        throw new ServiceException("房源查询服务暂不可用，请稍后重试");
    }

    @Override
    public RegionCityVo locateCity(LocationReqDTO reqDTO) {
        R<RegionCityVo> resp = mapFeignClient.locateCityByLocation(reqDTO);
        return resp != null ? resp.getData() : null;
    }

    private Long fetchCityHouseCount(Long cityId) {
        try {
            R<Long> resp = houseFeignClient.countUpHouseByCity(cityId);
            if (resp != null && resp.getData() != null) {
                return resp.getData();
            }
        } catch (Exception e) {
            log.warn("调用 meng-house 统计上架房源数失败: {}", e.getMessage());
        }
        return 0L;
    }
}
