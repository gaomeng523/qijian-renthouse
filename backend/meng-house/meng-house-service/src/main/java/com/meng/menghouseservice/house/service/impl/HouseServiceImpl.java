package com.meng.menghouseservice.house.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.github.benmanes.caffeine.cache.Cache;
import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.mengadminapi.config.feign.DictionaryFeignClient;
import com.meng.mengcommoncache.utils.CacheUtil;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.*;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.menghouseservice.house.domain.entity.House;
import com.meng.menghouseservice.house.domain.entity.HouseImage;
import com.meng.menghouseservice.house.mapper.HouseImageMapper;
import com.meng.menghouseservice.house.mapper.HouseMapper;
import com.meng.menghouseservice.house.service.IHouseService;
import com.meng.menghouseservice.house.mq.HouseVectorPublisher;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 房源管理服务实现类
 */
@Slf4j
@Service
public class HouseServiceImpl implements IHouseService {

    private static final Set<String> VALID_STATUSES = Set.of(
            HouseConstants.STATUS_UP,
            HouseConstants.STATUS_DOWN,
            HouseConstants.STATUS_RENTING
    );

    private static final List<String> HOUSE_DICT_TYPES = List.of(
            HouseConstants.DICT_RENT_TYPE,
            HouseConstants.DICT_ROOM_NUM,
            HouseConstants.DICT_POSITION,
            HouseConstants.DICT_ROOM_TAG,
            HouseConstants.DICT_DEVICE,
            HouseConstants.DICT_RENT_TIME
    );

    @Resource
    private HouseVectorPublisher vectorPublisher;

    @Resource
    private HouseMapper houseMapper;

    @Resource
    private HouseImageMapper houseImageMapper;

    @Resource
    private DictionaryFeignClient dictionaryFeignClient;

    @Resource
    private RedisService redisService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private Cache<String, Object> caffeineCache;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addOrEdit(HouseAddOrEditReqDTO reqDTO) {
        House house;
        Long oldCityId = null;
        boolean isEdit = reqDTO.getId() != null;
        if (isEdit) {
            house = selectForUpdate(reqDTO.getId());
            if (house == null || Objects.equals(house.getIsDeleted(), HouseConstants.DELETED)) {
                throw new ServiceException("房源不存在", ResultCode.DATA_NOT_FOUND.getCode());
            }
            oldCityId = house.getCityId();
        } else {
            house = new House();
            house.setIsDeleted(HouseConstants.NOT_DELETED);
        }

        BeanUtils.copyProperties(reqDTO, house, "id", "tags", "devices", "status");
        house.setTags(joinList(reqDTO.getTags()));
        house.setDevices(joinList(reqDTO.getDevices()));

        if (StringUtils.isNotBlank(reqDTO.getStatus())) {
            validateStatus(house.getStatus(), reqDTO.getStatus());
            house.setStatus(reqDTO.getStatus());
        } else if (!isEdit) {
            house.setStatus(HouseConstants.STATUS_UP);
        }

        if (StringUtils.isBlank(house.getCoverImage()) && !CollectionUtils.isEmpty(reqDTO.getImages())) {
            house.setCoverImage(reqDTO.getImages().get(0));
        }

        int affected = isEdit ? houseMapper.updateById(house) : houseMapper.insert(house);
        if (affected != 1) {
            throw new ServiceException(ResultCode.FAILED);
        }

        if (reqDTO.getImages() != null) {
            syncHouseImages(house.getId(), reqDTO.getImages(), house.getCoverImage());
        }
        evictAfterCommit(house.getId(), house.getStatus(), oldCityId, house.getCityId());
        return house.getId();
    }

    @Override
    public BasePageVO<HouseListItemVO> adminList(HouseAdminListReqDTO reqDTO) {
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(House::getIsDeleted, HouseConstants.NOT_DELETED);

        if (StringUtils.isNotBlank(reqDTO.getKeyword())) {
            String kw = reqDTO.getKeyword().trim();
            wrapper.and(w -> w.like(House::getTitle, kw)
                    .or().like(House::getCommunityName, kw)
                    .or().like(House::getAddress, kw));
        }
        if (reqDTO.getCityId() != null) {
            wrapper.eq(House::getCityId, reqDTO.getCityId());
        }
        if (StringUtils.isNotBlank(reqDTO.getRentType())) {
            wrapper.eq(House::getRentType, reqDTO.getRentType());
        }
        if (StringUtils.isNotBlank(reqDTO.getRoomNum())) {
            wrapper.eq(House::getRoomNum, reqDTO.getRoomNum());
        }
        if (StringUtils.isNotBlank(reqDTO.getStatus())) {
            wrapper.eq(House::getStatus, reqDTO.getStatus());
        }
        wrapper.orderByDesc(House::getUpdateTime).orderByDesc(House::getId);

        Page<House> page = houseMapper.selectPage(
                new Page<>(reqDTO.getPageNo().longValue(), reqDTO.getPageSize().longValue()),
                wrapper
        );
        return buildPageVO(page);
    }

    @Override
    public BasePageVO<HouseListItemVO> searchList(HouseSearchReqDTO reqDTO) {
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(House::getIsDeleted, HouseConstants.NOT_DELETED)
                .eq(House::getStatus, HouseConstants.STATUS_UP);

        if (reqDTO.getCityId() != null) {
            wrapper.eq(House::getCityId, reqDTO.getCityId());
        }
        if (reqDTO.getRegionId() != null) {
            wrapper.eq(House::getRegionId, reqDTO.getRegionId());
        }
        if (StringUtils.isNotBlank(reqDTO.getKeyword())) {
            String kw = reqDTO.getKeyword().trim();
            wrapper.and(w -> w.like(House::getTitle, kw)
                    .or().like(House::getCommunityName, kw)
                    .or().like(House::getAddress, kw));
        }
        wrapper.like(StringUtils.isNotBlank(reqDTO.getCityName()), House::getCityName, reqDTO.getCityName())
                .like(StringUtils.isNotBlank(reqDTO.getRegionName()), House::getRegionName, reqDTO.getRegionName());
        applyPriceRange(wrapper, reqDTO);

        if (StringUtils.isNotBlank(reqDTO.getRentType())) {
            wrapper.eq(House::getRentType, reqDTO.getRentType());
        }
        if (StringUtils.isNotBlank(reqDTO.getRoomNum())) {
            wrapper.eq(House::getRoomNum, reqDTO.getRoomNum());
        }
        if (StringUtils.isNotBlank(reqDTO.getPosition())) {
            wrapper.eq(House::getPosition, reqDTO.getPosition());
        }
        if (!CollectionUtils.isEmpty(reqDTO.getTags())) {
            for (String tag : reqDTO.getTags()) {
                if (StringUtils.isNotBlank(tag)) {
                    wrapper.like(House::getTags, tag.trim());
                }
            }
        }

        applySort(wrapper, reqDTO.getSortBy());

        Page<House> page = houseMapper.selectPage(
                new Page<>(reqDTO.getPageNo().longValue(), reqDTO.getPageSize().longValue()),
                wrapper
        );
        return buildPageVO(page);
    }

    @Override
    public HouseDetailVO getDetail(Long id, boolean admin) {
        // C 端详情走 Caffeine + Redis 二级缓存（含空值防穿透）
        if (!admin) {
            if (isNullCached(id)) {
                throw invisibleHouse();
            }
            String detailKey = HouseConstants.CACHE_HOUSE_DETAIL_PREFIX + id;
            HouseDetailVO cached = null;
            try {
                cached = CacheUtil.getL2Cache(
                        redisService, detailKey, new TypeReference<HouseDetailVO>() {}, caffeineCache);
            } catch (Exception e) {
                log.warn("读取房源详情二级缓存失败, id={}, 回源DB: {}", id, e.getMessage());
            }
            // 可见性校验放在缓存异常处理之外，避免拒绝访问后继续回源。
            if (cached != null) {
                requirePublicDetail(id, cached.getStatus());
                return cached;
            }
        }

        House house = houseMapper.selectById(id);
        if (house == null || Objects.equals(house.getIsDeleted(), HouseConstants.DELETED)) {
            if (!admin) {
                setNullCache(id);
                throw invisibleHouse();
            }
            throw new ServiceException("房源不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if (!admin) {
            requirePublicDetail(id, house.getStatus());
        }

        Map<String, Map<String, String>> dictMap = loadDictValueMap();
        HouseDetailVO vo = new HouseDetailVO();
        fillListItemVO(house, vo, dictMap);

        List<String> deviceKeys = splitList(house.getDevices());
        vo.setDevices(deviceKeys);
        vo.setDeviceNames(translateKeys(deviceKeys, dictMap.get(HouseConstants.DICT_DEVICE)));

        List<HouseImage> imageList = houseImageMapper.selectList(
                new LambdaQueryWrapper<HouseImage>()
                        .eq(HouseImage::getHouseId, id)
                        .orderByAsc(HouseImage::getSort)
                        .orderByAsc(HouseImage::getId)
        );
        vo.setImages(imageList.stream().map(HouseImage::getImageUrl).collect(Collectors.toList()));
        vo.setDescription(house.getDescription());
        vo.setLandlordId(house.getLandlordId());

        if (!admin) {
            String detailKey = HouseConstants.CACHE_HOUSE_DETAIL_PREFIX + id;
            long ttlMinutes = HouseConstants.CACHE_DETAIL_TTL_MINUTES + ThreadLocalRandom.current().nextInt(6);
            try {
                CacheUtil.setL2Cache(redisService, detailKey, vo, caffeineCache, ttlMinutes, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("写入房源详情二级缓存失败, id={}: {}", id, e.getMessage());
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateStatus(HouseStatusReqDTO reqDTO) {
        House house = selectForUpdate(reqDTO.getId());
        if (house == null || Objects.equals(house.getIsDeleted(), HouseConstants.DELETED)) {
            throw new ServiceException("房源不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        validateStatus(house.getStatus(), reqDTO.getStatus());
        house.setStatus(reqDTO.getStatus());
        boolean updated = houseMapper.updateById(house) > 0;
        if (updated) {
            evictAfterCommit(house.getId(), house.getStatus(), house.getCityId(), null);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteHouse(Long id) {
        House house = selectForUpdate(id);
        if (house == null || Objects.equals(house.getIsDeleted(), HouseConstants.DELETED)) {
            throw new ServiceException("房源不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        validateStatus(house.getStatus(), HouseConstants.STATUS_DOWN);
        house.setIsDeleted(HouseConstants.DELETED);
        house.setStatus(HouseConstants.STATUS_DOWN);
        boolean updated = houseMapper.updateById(house) > 0;
        if (updated) {
            evictAfterCommit(house.getId(), house.getStatus(), house.getCityId(), null);
        }
        return updated;
    }

    @Override
    public HouseInfoDTO getHouseInfo(Long id) {
        House house = houseMapper.selectById(id);
        if (house == null || Objects.equals(house.getIsDeleted(), HouseConstants.DELETED)) {
            return null;
        }
        return toHouseInfo(house, loadDictValueMap());
    }

    @Override
    public List<HouseInfoDTO> getHouseInfos(List<Long> ids) {
        // 1. 收藏和足迹保留下架、出租中的房源，仅排除已删除的房源
        if (CollectionUtils.isEmpty(ids)) {
            return Collections.emptyList();
        }
        List<Long> houseIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (houseIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<House> houses = houseMapper.selectList(new LambdaQueryWrapper<House>()
                .in(House::getId, houseIds)
                .eq(House::getIsDeleted, HouseConstants.NOT_DELETED));
        if (houses.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 同一批房源共用一次字典查询
        Map<String, Map<String, String>> dict = loadDictValueMap();
        return houses.stream().map(house -> toHouseInfo(house, dict)).toList();
    }

    private HouseInfoDTO toHouseInfo(House house, Map<String, Map<String, String>> dict) {
        HouseInfoDTO dto = new HouseInfoDTO();
        BeanUtils.copyProperties(house, dto);
        dto.setRoomNumName(lookupDict(dict, HouseConstants.DICT_ROOM_NUM, house.getRoomNum()));
        dto.setRentTypeName(lookupDict(dict, HouseConstants.DICT_RENT_TYPE, house.getRentType()));
        return dto;
    }

    @Override
    public Long countUpHouseByCity(Long cityId) {
        String cacheKey = HouseConstants.CACHE_HOUSE_CITY_COUNT_PREFIX + (cityId != null ? cityId : "all");
        try {
            Long cached = CacheUtil.getL2Cache(
                    redisService, cacheKey, new TypeReference<Long>() {}, caffeineCache);
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取城市房源统计缓存失败, key={}, 回源DB: {}", cacheKey, e.getMessage());
        }

        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(House::getIsDeleted, HouseConstants.NOT_DELETED)
                .eq(House::getStatus, HouseConstants.STATUS_UP);
        if (cityId != null) {
            wrapper.eq(House::getCityId, cityId);
        }
        Long count = houseMapper.selectCount(wrapper);
        long ttlMinutes = HouseConstants.CACHE_CITY_COUNT_TTL_MINUTES + ThreadLocalRandom.current().nextInt(4);
        try {
            CacheUtil.setL2Cache(redisService, cacheKey, count, caffeineCache, ttlMinutes, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入城市房源统计缓存失败, key={}: {}", cacheKey, e.getMessage());
        }
        return count;
    }

    @Override
    public Boolean evictHouseCache(Long id) {
        House house = houseMapper.selectById(id);
        // 订单支付与退租已在订单事务提交后调用此入口
        vectorPublisher.publish(id, house == null ? null : house.getStatus());
        evictHouseCache(id, house != null ? house.getCityId() : null, null);
        return true;
    }

    @Override
    public Boolean refreshAllCache() {
        // 1 清空本地 Caffeine 缓存
        caffeineCache.invalidateAll();
        // 2 清理 Redis 中 house:* 相关缓存键
        try {
            Set<String> keys = stringRedisTemplate.keys("house:*");
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理 Redis house:* 缓存失败: {}", e.getMessage());
        }
        // 3 立即预热字典映射和全国上架房源统计
        loadDictValueMap();
        countUpHouseByCity(null);
        log.info("房源管理全量缓存刷新完成");
        return true;
    }

    /** 绕过详情缓存，批量读取最新上架房源、图片与中文词典。 */
    @Override
    public List<HouseDetailVO> loadUpDetails(List<Long> ids, Long afterId) {
        // 1. 校验查询方式并限制单批规模
        if (afterId == null ? CollectionUtils.isEmpty(ids) || ids.size() > 50 : ids != null || afterId < 0) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        LambdaQueryWrapper<House> query = new LambdaQueryWrapper<House>()
                .eq(House::getIsDeleted, HouseConstants.NOT_DELETED)
                .eq(House::getStatus, HouseConstants.STATUS_UP);
        if (ids != null) {
            query.in(House::getId, ids);
        } else {
            query.gt(House::getId, afterId);
        }
        List<House> rows = houseMapper.selectList(query.orderByAsc(House::getId).last("LIMIT 50"));
        if (rows.isEmpty()) {
            return List.of();
        }

        // 2. 同批共用字典与图片查询
        Map<String, Map<String, String>> dict = loadDictValueMap();
        Map<Long, List<String>> images = houseImageMapper.selectList(new LambdaQueryWrapper<HouseImage>()
                        .in(HouseImage::getHouseId, rows.stream().map(House::getId).toList())
                        .orderByAsc(HouseImage::getSort, HouseImage::getId))
                .stream().collect(Collectors.groupingBy(HouseImage::getHouseId,
                        Collectors.mapping(HouseImage::getImageUrl, Collectors.toList())));
        return rows.stream().map(row -> {
            HouseDetailVO vo = new HouseDetailVO();
            fillListItemVO(row, vo, dict);
            vo.setDescription(row.getDescription());
            vo.setDevices(splitList(row.getDevices()));
            vo.setDeviceNames(translateKeys(vo.getDevices(), dict.get(HouseConstants.DICT_DEVICE)));
            vo.setImages(images.getOrDefault(row.getId(), List.of()));
            vo.setLandlordId(row.getLandlordId());
            vo.setLandlordPhone(null);
            vo.setLandlordName(null);
            return vo;
        }).toList();
    }

    private void syncHouseImages(Long houseId, List<String> images, String coverImage) {
        houseImageMapper.delete(new LambdaQueryWrapper<HouseImage>().eq(HouseImage::getHouseId, houseId));
        int sort = 1;
        for (String url : images) {
            if (StringUtils.isBlank(url)) {
                continue;
            }
            HouseImage img = new HouseImage();
            img.setHouseId(houseId);
            img.setImageUrl(url.trim());
            img.setSort(sort);
            img.setIsCover(Objects.equals(url.trim(), coverImage) || sort == 1 ? 1 : 0);
            houseImageMapper.insert(img);
            sort++;
        }
    }

    private BasePageVO<HouseListItemVO> buildPageVO(Page<House> page) {
        BasePageVO<HouseListItemVO> result = new BasePageVO<>();
        result.setTotals(((Long) page.getTotal()).intValue());
        result.setTotalPages(((Long) page.getPages()).intValue());

        if (CollectionUtils.isEmpty(page.getRecords())) {
            result.setList(new ArrayList<>());
            return result;
        }

        Map<String, Map<String, String>> dictMap = loadDictValueMap();
        List<HouseListItemVO> voList = new ArrayList<>();
        for (House house : page.getRecords()) {
            HouseListItemVO vo = new HouseListItemVO();
            fillListItemVO(house, vo, dictMap);
            voList.add(vo);
        }
        result.setList(voList);
        return result;
    }

    private void fillListItemVO(House house, HouseListItemVO vo, Map<String, Map<String, String>> dictMap) {
        BeanUtils.copyProperties(house, vo, "tags");
        vo.setRentTypeName(lookupDict(dictMap, HouseConstants.DICT_RENT_TYPE, house.getRentType()));
        vo.setRoomNumName(lookupDict(dictMap, HouseConstants.DICT_ROOM_NUM, house.getRoomNum()));
        vo.setPositionName(lookupDict(dictMap, HouseConstants.DICT_POSITION, house.getPosition()));
        vo.setRentTimeName(lookupDict(dictMap, HouseConstants.DICT_RENT_TIME, house.getRentTime()));

        List<String> tagKeys = splitList(house.getTags());
        vo.setTags(tagKeys);
        vo.setTagNames(translateKeys(tagKeys, dictMap.get(HouseConstants.DICT_ROOM_TAG)));
    }

    private Map<String, Map<String, String>> loadDictValueMap() {
        try {
            Map<String, List<DictionaryDataDTO>> rawCache = CacheUtil.getL2Cache(
                    redisService,
                    HouseConstants.CACHE_HOUSE_DICT_KEY,
                    new TypeReference<Map<String, List<DictionaryDataDTO>>>() {},
                    caffeineCache
            );
            if (rawCache != null && !rawCache.isEmpty()) {
                return convertDictMap(rawCache);
            }
        } catch (Exception e) {
            log.warn("读取房源字典二级缓存失败，回源 Feign: {}", e.getMessage());
        }

        Map<String, Map<String, String>> result = new HashMap<>();
        try {
            Map<String, List<DictionaryDataDTO>> raw = dictionaryFeignClient.selectDictDataByTypes(HOUSE_DICT_TYPES);
            if (raw != null && !raw.isEmpty()) {
                try {
                    CacheUtil.setL2Cache(redisService, HouseConstants.CACHE_HOUSE_DICT_KEY, raw,
                            caffeineCache, HouseConstants.CACHE_DICT_TTL_MINUTES, TimeUnit.MINUTES);
                } catch (Exception e) {
                    log.warn("写入房源字典二级缓存失败: {}", e.getMessage());
                }
                return convertDictMap(raw);
            }
        } catch (Exception e) {
            log.warn("调用 meng-admin 字典服务失败，返回原始字典键: {}", e.getMessage());
        }
        return result;
    }

    private Map<String, Map<String, String>> convertDictMap(Map<String, List<DictionaryDataDTO>> raw) {
        Map<String, Map<String, String>> result = new HashMap<>();
        for (Map.Entry<String, List<DictionaryDataDTO>> entry : raw.entrySet()) {
            Map<String, String> itemMap = new HashMap<>();
            if (entry.getValue() != null) {
                for (DictionaryDataDTO dto : entry.getValue()) {
                    itemMap.put(dto.getDataKey(), dto.getValue());
                }
            }
            result.put(entry.getKey(), itemMap);
        }
        return result;
    }

    private void evictAfterCommit(Long houseId, String status, Long oldCityId, Long newCityId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 仅提交成功后发送房源向量通知并清理缓存。 */
            @Override
            public void afterCommit() {
                vectorPublisher.publish(houseId, status);
                evictHouseCache(houseId, oldCityId, newCityId);
            }
        });
    }

    /**
     * 写操作后主动失效相关二级缓存（先删 Redis + 本地 Caffeine）
     */
    private void evictHouseCache(Long houseId, Long oldCityId, Long newCityId) {
        if (houseId != null) {
            evictKey(HouseConstants.CACHE_HOUSE_DETAIL_PREFIX + houseId);
            evictKey(HouseConstants.CACHE_HOUSE_NULL_PREFIX + houseId);
        }
        evictKey(HouseConstants.CACHE_HOUSE_CITY_COUNT_PREFIX + "all");
        if (oldCityId != null) {
            evictKey(HouseConstants.CACHE_HOUSE_CITY_COUNT_PREFIX + oldCityId);
        }
        if (newCityId != null && !Objects.equals(newCityId, oldCityId)) {
            evictKey(HouseConstants.CACHE_HOUSE_CITY_COUNT_PREFIX + newCityId);
        }
    }

    private void evictKey(String key) {
        try {
            caffeineCache.invalidate(key);
            redisService.deleteObject(key);
        } catch (Exception e) {
            log.warn("删除缓存失败, key={}: {}", key, e.getMessage());
        }
    }

    private void requirePublicDetail(Long id, String status) {
        if (!HouseConstants.STATUS_UP.equals(status) && !HouseConstants.STATUS_RENTING.equals(status)) {
            setNullCache(id);
            throw invisibleHouse();
        }
    }

    private ServiceException invisibleHouse() {
        return new ServiceException("房源已下架或不可见", ResultCode.HOUSE_STATUS_ERROR.getCode());
    }

    private boolean isNullCached(Long houseId) {
        String nullKey = HouseConstants.CACHE_HOUSE_NULL_PREFIX + houseId;
        try {
            Boolean flag = CacheUtil.getL2Cache(redisService, nullKey, new TypeReference<Boolean>() {}, caffeineCache);
            return Boolean.TRUE.equals(flag);
        } catch (Exception e) {
            return false;
        }
    }

    private void setNullCache(Long houseId) {
        String nullKey = HouseConstants.CACHE_HOUSE_NULL_PREFIX + houseId;
        try {
            CacheUtil.setL2Cache(redisService, nullKey, Boolean.TRUE, caffeineCache,
                    HouseConstants.CACHE_NULL_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入空值防穿透缓存失败, id={}: {}", houseId, e.getMessage());
        }
    }

    private String lookupDict(Map<String, Map<String, String>> dictMap, String typeKey, String dataKey) {
        if (StringUtils.isBlank(dataKey)) {
            return "";
        }
        Map<String, String> itemMap = dictMap.get(typeKey);
        if (itemMap == null) {
            return dataKey;
        }
        return itemMap.getOrDefault(dataKey, dataKey);
    }

    private List<String> translateKeys(List<String> keys, Map<String, String> itemMap) {
        if (CollectionUtils.isEmpty(keys)) {
            return new ArrayList<>();
        }
        return keys.stream()
                .map(k -> itemMap != null ? itemMap.getOrDefault(k, k) : k)
                .collect(Collectors.toList());
    }

    private void applyPriceRange(LambdaQueryWrapper<House> wrapper, HouseSearchReqDTO reqDTO) {
        if (StringUtils.isNotBlank(reqDTO.getRentRange())) {
            switch (reqDTO.getRentRange()) {
                case HouseConstants.RANGE_1 -> wrapper.lt(House::getPrice, BigDecimal.valueOf(1000));
                case HouseConstants.RANGE_2 -> wrapper.ge(House::getPrice, BigDecimal.valueOf(1000))
                        .le(House::getPrice, BigDecimal.valueOf(1500));
                case HouseConstants.RANGE_3 -> wrapper.ge(House::getPrice, BigDecimal.valueOf(1500))
                        .le(House::getPrice, BigDecimal.valueOf(2000));
                case HouseConstants.RANGE_4 -> wrapper.ge(House::getPrice, BigDecimal.valueOf(2000))
                        .le(House::getPrice, BigDecimal.valueOf(3000));
                case HouseConstants.RANGE_5 -> wrapper.ge(House::getPrice, BigDecimal.valueOf(3000))
                        .le(House::getPrice, BigDecimal.valueOf(5000));
                case HouseConstants.RANGE_6 -> wrapper.gt(House::getPrice, BigDecimal.valueOf(5000));
                default -> {
                    // 忽略未知区间键值
                }
            }
        }
        if (reqDTO.getMinPrice() != null) {
            wrapper.ge(House::getPrice, reqDTO.getMinPrice());
        }
        if (reqDTO.getMaxPrice() != null) {
            wrapper.le(House::getPrice, reqDTO.getMaxPrice());
        }
    }

    private void applySort(LambdaQueryWrapper<House> wrapper, String sortBy) {
        if (StringUtils.isBlank(sortBy)) {
            wrapper.orderByDesc(House::getUpdateTime).orderByDesc(House::getId);
            return;
        }
        switch (sortBy) {
            case "price_asc" -> wrapper.orderByAsc(House::getPrice).orderByDesc(House::getId);
            case "price_desc" -> wrapper.orderByDesc(House::getPrice).orderByDesc(House::getId);
            case "area_desc" -> wrapper.orderByDesc(House::getArea).orderByDesc(House::getId);
            case "newest" -> wrapper.orderByDesc(House::getCreateTime).orderByDesc(House::getId);
            default -> wrapper.orderByDesc(House::getUpdateTime).orderByDesc(House::getId);
        }
    }

    private House selectForUpdate(Long id) {
        return houseMapper.selectOne(new LambdaQueryWrapper<House>()
                .eq(House::getId, id)
                .last("FOR UPDATE"));
    }

    private void validateStatus(String oldStatus, String status) {
        if (!Objects.equals(oldStatus, status) && (HouseConstants.STATUS_RENTING.equals(oldStatus)
                || HouseConstants.STATUS_RENTING.equals(status))) {
            throw new ServiceException("出租状态只能通过签约或退租变更", ResultCode.HOUSE_STATUS_ERROR.getCode());
        }
        if (status == null || !VALID_STATUSES.contains(status)) {
            throw new ServiceException("不支持的房源状态: " + status + "（仅支持 UP/DOWN/RENTING）", ResultCode.INVALID_PARA.getCode());
        }
    }

    private String joinList(List<String> list) {
        if (CollectionUtils.isEmpty(list)) {
            return "";
        }
        return list.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .distinct()
                .collect(Collectors.joining(","));
    }

    private List<String> splitList(String csv) {
        if (StringUtils.isBlank(csv)) {
            return new ArrayList<>();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toList());
    }
}
