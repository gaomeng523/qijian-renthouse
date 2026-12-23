package com.meng.mengaiservice.sync.service.impl;

import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengaiservice.sync.domain.vo.HouseIndexStatusVO;
import com.meng.mengaiservice.sync.service.HouseTextBuilder;
import com.meng.mengaiservice.sync.service.IHouseVectorIndexService;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 维护可从房源服务重建的搜索索引。一个房源固定对应一个向量点，全量扫描和增量消息共用写入规则。
 * 同一实例内，重建期间成功处理的增量点记入 changed，既防止旧扫描结果覆盖新房态，也防止收尾误删。
 */
@Slf4j
@Service
public class HouseVectorIndexServiceImpl implements IHouseVectorIndexService {

    @Resource
    private HouseFeignClient houseFeignClient;

    @Resource
    private AiProperties properties;

    @Resource
    private DashScopeModels models;

    @Resource
    private QdrantStore store;

    private final Object pointLock = new Object();
    private final Set<String> changed = new HashSet<>();
    private boolean rebuilding;
    private volatile LocalDateTime lastSyncTime;

    /** 游标遍历上架房源，完整扫描成功后才清理多余点。 */
    @Override
    public synchronized int rebuild() {
        if (!properties.getDashscope().configured()) {
            throw new ServiceException("请先配置 DASHSCOPE_API_KEY");
        }
        // 方法锁串行化多次重建，增量只竞争 pointLock，因此不必等整轮扫描结束。
        synchronized (pointLock) {
            rebuilding = true;
        }
        try {
            // 1. 记录重建前的点，避免清空正在使用的集合
            store.ensure(collection());
            Set<String> stale = store.pointIds(collection());
            long cursor = 0;
            int count = 0;
            // 2. 仅接受单调递增的房源主键
            while (true) {
                List<HouseDetailVO> rows = data(houseFeignClient.scanUp(cursor));
                if (rows.isEmpty()) {
                    break;
                }
                for (HouseDetailVO row : rows) {
                    if (row.getId() <= cursor || !HouseConstants.STATUS_UP.equals(row.getStatus())) {
                        throw new ServiceException("上架房源扫描异常");
                    }
                    cursor = row.getId();
                    // 全量向量计算放在锁外。等待模型期间房态可能变化，写入前须在锁内再查 changed。
                    float[] vector = models.embed(HouseTextBuilder.build(row));
                    synchronized (pointLock) {
                        if (!changed.contains(uuid(cursor))) {
                            write(row, vector);
                            count++;
                        }
                    }
                    stale.remove(uuid(cursor));
                }
            }
            // 3. 上架集合为空时也要清理下架残留
            synchronized (pointLock) {
                // 扫描游标经过后才重新上架的房源也可能在 stale 中，先排除增量处理过的点。
                stale.removeAll(changed);
                store.delete(collection(), stale);
            }
            lastSyncTime = LocalDateTime.now();
            return count;
        } catch (ServiceException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("全量同步中断，原因={}", e.getClass().getSimpleName());
            throw new ServiceException("房源或向量服务不可用，请稍后重新同步");
        } finally {
            synchronized (pointLock) {
                changed.clear();
                rebuilding = false;
            }
        }
    }

    /** 重新读取上架快照，抵御消息重放及上下架乱序。 */
    @Override
    public void sync(Long houseId) {
        synchronized (pointLock) {
            // 1. 下架操作无需等待重建完成或调用向量模型
            // 只把成功响应中的空列表当作查无上架记录。远端调用失败由 data 抛出，避免误删。
            List<HouseDetailVO> rows = data(houseFeignClient.upDetails(List.of(houseId)));
            if (rows.isEmpty() || !HouseConstants.STATUS_UP.equals(rows.get(0).getStatus())) {
                store.delete(collection(), List.of(uuid(houseId)));
            } else {
                store.ensure(collection());
                HouseDetailVO row = rows.get(0);
                write(row, models.embed(HouseTextBuilder.build(row)));
            }
            // 2. 防止同一轮全量扫描用过期数据覆盖本次变更
            if (rebuilding) {
                changed.add(uuid(houseId));
            }
            lastSyncTime = LocalDateTime.now();
        }
    }

    /** 复用房源统计接口，两端分别探测，区分真实零值与服务不可用。 */
    @Override
    public HouseIndexStatusVO status() {
        HouseIndexStatusVO result = new HouseIndexStatusVO();
        result.setLastSyncTime(lastSyncTime);
        try {
            result.setUpCount(data(houseFeignClient.countUpHouseByCity(null)));
        } catch (RuntimeException e) {
            log.warn("读取上架房源数量失败");
        }
        try {
            result.setPointCount(store.count(collection()));
            result.setQdrantOnline(true);
        } catch (RuntimeException e) {
            result.setQdrantOnline(false);
        }
        return result;
    }

    private void write(HouseDetailVO house, float[] vector) {
        // 向量用中文描述做语义匹配，Payload 保留原始字典键和数值，供精确匹配及价格范围过滤。
        Map<String, Object> payload = new HashMap<>();
        payload.put("houseId", house.getId());
        payload.put("cityId", house.getCityId());
        payload.put("cityName", house.getCityName());
        payload.put("regionName", house.getRegionName());
        payload.put("price", house.getPrice());
        payload.put("area", house.getArea());
        payload.put("rentType", house.getRentType());
        payload.put("roomNum", house.getRoomNum());
        payload.put("status", house.getStatus());
        store.upsert(collection(), uuid(house.getId()), vector, payload);
    }

    private String collection() {
        return properties.getQdrant().getHouses();
    }

    private String uuid(Long id) {
        // 固定前缀和 UTF-8 编码使同一房源始终生成相同的 UUID，重复投递只覆盖原点，删除也能直接定位。
        return UUID.nameUUIDFromBytes(("house:" + id).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private <T> T data(R<T> response) {
        if (response == null || response.getCode() != ResultCode.SUCCESS.getCode() || response.getData() == null) {
            throw new ServiceException("房源服务未返回有效数据");
        }
        return response.getData();
    }
}
