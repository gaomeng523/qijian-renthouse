package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderservice.domain.entity.HouseBrowseHistory;
import com.meng.mengorderservice.domain.entity.HouseFavorite;
import com.meng.mengorderservice.domain.entity.HouseSnapshot;
import com.meng.mengorderservice.mapper.HouseBrowseHistoryMapper;
import com.meng.mengorderservice.mapper.HouseFavoriteMapper;
import jakarta.annotation.Resource;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 房源收藏与浏览足迹控制器
 */
@Slf4j
@RestController
public class InteractionController {

    @Resource
    private HouseFavoriteMapper favoriteMapper;

    @Resource
    private HouseBrowseHistoryMapper historyMapper;

    @Resource
    private HouseFeignClient houseFeignClient;

    // ==================== 收藏 ====================

    /**
     * 收藏 / 取消收藏切换（返回 true=已收藏，false=已取消）
     */
    @PostMapping("/favorite/toggle")
    public R<Boolean> toggleFavorite(@RequestBody UserHouseReq req) {
        if (req.getUserId() == null || req.getHouseId() == null) {
            throw new ServiceException("userId 和 houseId 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        HouseFavorite existing = favoriteMapper.selectOne(new LambdaQueryWrapper<HouseFavorite>()
                .eq(HouseFavorite::getUserId, req.getUserId())
                .eq(HouseFavorite::getHouseId, req.getHouseId()));
        if (existing != null) {
            favoriteMapper.deleteById(existing.getId());
            return R.ok(false);
        }
        HouseFavorite fav = new HouseFavorite();
        fav.setUserId(req.getUserId());
        fav.setHouseId(req.getHouseId());
        HouseInfoDTO info = fetchHouseInfo(req.getHouseId());
        if (info != null) {
            fav.setHouseTitle(info.getTitle());
            fav.setHousePrice(info.getPrice());
            fav.setCoverImage(info.getCoverImage());
        }
        favoriteMapper.insert(fav);
        return R.ok(true);
    }

    /**
     * 查询某房源是否已被用户收藏
     */
    @GetMapping("/favorite/check")
    public R<Boolean> checkFavorite(@RequestParam("userId") Long userId, @RequestParam("houseId") Long houseId) {
        Long count = favoriteMapper.selectCount(new LambdaQueryWrapper<HouseFavorite>()
                .eq(HouseFavorite::getUserId, userId)
                .eq(HouseFavorite::getHouseId, houseId));
        return R.ok(count > 0);
    }

    /**
     * 我的收藏列表
     */
    @GetMapping("/favorite/list")
    public R<List<HouseFavorite>> listFavorites(@RequestParam("userId") Long userId) {
        List<HouseFavorite> rows = favoriteMapper.selectList(new LambdaQueryWrapper<HouseFavorite>()
                .eq(HouseFavorite::getUserId, userId)
                .orderByDesc(HouseFavorite::getCreateTime));
        enrichHouses(rows);
        return R.ok(rows);
    }

    // ==================== 浏览足迹 ====================

    /**
     * 记录房源浏览足迹（同一房源仅保留一条并更新浏览时间）
     */
    @PostMapping("/history/record")
    public R<Boolean> recordHistory(@RequestBody UserHouseReq req) {
        if (req.getUserId() == null || req.getHouseId() == null) {
            throw new ServiceException("userId 和 houseId 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        HouseBrowseHistory existing = historyMapper.selectOne(new LambdaQueryWrapper<HouseBrowseHistory>()
                .eq(HouseBrowseHistory::getUserId, req.getUserId())
                .eq(HouseBrowseHistory::getHouseId, req.getHouseId()));
        HouseInfoDTO info = fetchHouseInfo(req.getHouseId());
        if (existing != null) {
            existing.setBrowseTime(LocalDateTime.now());
            if (info != null) {
                existing.setHouseTitle(info.getTitle());
                existing.setHousePrice(info.getPrice());
                existing.setCoverImage(info.getCoverImage());
            }
            historyMapper.updateById(existing);
        } else {
            HouseBrowseHistory history = new HouseBrowseHistory();
            history.setUserId(req.getUserId());
            history.setHouseId(req.getHouseId());
            history.setBrowseTime(LocalDateTime.now());
            if (info != null) {
                history.setHouseTitle(info.getTitle());
                history.setHousePrice(info.getPrice());
                history.setCoverImage(info.getCoverImage());
            }
            historyMapper.insert(history);
        }
        return R.ok(true);
    }

    /**
     * 我的浏览足迹列表
     */
    @GetMapping("/history/list")
    public R<List<HouseBrowseHistory>> listHistory(
            @RequestParam("userId") Long userId,
            @RequestParam(value = "limit", required = false, defaultValue = "20") Integer limit) {
        int max = (limit == null || limit < 1 || limit > 100) ? 20 : limit;
        List<HouseBrowseHistory> rows = historyMapper.selectList(new LambdaQueryWrapper<HouseBrowseHistory>()
                .eq(HouseBrowseHistory::getUserId, userId)
                .orderByDesc(HouseBrowseHistory::getBrowseTime)
                .last("LIMIT " + max));
        enrichHouses(rows);
        return R.ok(rows);
    }

    /**
     * 清空我的浏览足迹
     */
    @DeleteMapping("/history/clear")
    public R<Boolean> clearHistory(@RequestParam("userId") Long userId) {
        historyMapper.delete(new LambdaQueryWrapper<HouseBrowseHistory>().eq(HouseBrowseHistory::getUserId, userId));
        return R.ok(true);
    }

    private void enrichHouses(List<? extends HouseSnapshot> rows) {
        // 1. 按房源编号去重，空列表不调用房源服务
        List<Long> houseIds = rows.stream().map(HouseSnapshot::getHouseId)
                .filter(Objects::nonNull).distinct().toList();
        if (houseIds.isEmpty()) {
            return;
        }

        // 2. 一次批量查询，房源服务不可用时仍返回原快照
        Map<Long, HouseInfoDTO> byId = new HashMap<>();
        try {
            R<List<HouseInfoDTO>> resp = houseFeignClient.getHouseInfos(houseIds);
            if (resp == null || resp.getCode() != ResultCode.SUCCESS.getCode() || resp.getData() == null) {
                log.warn("批量查询房源失败，保留快照，响应码={}", resp == null ? null : resp.getCode());
                return;
            }
            for (HouseInfoDTO info : resp.getData()) {
                if (info != null && info.getId() != null) {
                    byId.put(info.getId(), info);
                }
            }
        } catch (Exception e) {
            log.warn("批量查询房源失败，保留快照: {}", e.getMessage());
            return;
        }

        // 3. 保持原列表顺序，仅补齐缺失的快照字段，不回写数据库
        for (HouseSnapshot row : rows) {
            HouseInfoDTO info = byId.get(row.getHouseId());
            if (info == null) {
                continue;
            }
            row.setCurrentPrice(info.getPrice());
            row.setCurrentStatus(info.getStatus());
            row.setCityName(info.getCityName());
            row.setRegionName(info.getRegionName());
            row.setCommunityName(info.getCommunityName());
            row.setArea(info.getArea());
            row.setRoomNum(info.getRoomNum());
            row.setRoomNumName(info.getRoomNumName());
            row.setRentType(info.getRentType());
            row.setRentTypeName(info.getRentTypeName());
            if (!StringUtils.hasText(row.getHouseTitle())) {
                row.setHouseTitle(info.getTitle());
            }
            if (row.getHousePrice() == null) {
                row.setHousePrice(info.getPrice());
            }
            if (!StringUtils.hasText(row.getCoverImage())) {
                row.setCoverImage(info.getCoverImage());
            }
        }
    }

    private HouseInfoDTO fetchHouseInfo(Long houseId) {
        try {
            R<HouseInfoDTO> resp = houseFeignClient.getHouseInfo(houseId);
            return resp != null ? resp.getData() : null;
        } catch (Exception e) {
            log.warn("获取房源快照失败 houseId={}: {}", houseId, e.getMessage());
            return null;
        }
    }

    @Data
    public static class UserHouseReq {
        private Long userId;
        private Long houseId;
    }
}
