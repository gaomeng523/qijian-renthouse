package com.meng.menghouseservice.house.service;

import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.menghouseapi.domain.dto.*;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;

import java.util.List;

/**
 * 房源管理服务接口
 */
public interface IHouseService {

    /**
     * 新增或编辑房源
     */
    Long addOrEdit(HouseAddOrEditReqDTO reqDTO);

    /**
     * 管理端分页查询房源
     */
    BasePageVO<HouseListItemVO> adminList(HouseAdminListReqDTO reqDTO);

    /**
     * C端分页筛选查询房源（仅查上架 UP 房源）
     */
    BasePageVO<HouseListItemVO> searchList(HouseSearchReqDTO reqDTO);

    /**
     * 查询房源详情（上架和出租中可公开查看，下架仅管理端可见）
     */
    HouseDetailVO getDetail(Long id, boolean admin);

    /**
     * 更新房源上下架状态（UP / DOWN）
     */
    Boolean updateStatus(HouseStatusReqDTO reqDTO);

    /**
     * 逻辑删除房源
     */
    Boolean deleteHouse(Long id);

    /**
     * 获取房源基础信息（供 Feign 内部调用）
     */
    HouseInfoDTO getHouseInfo(Long id);

    /** 批量查询未删除房源的基础信息，不限上架状态。 */
    List<HouseInfoDTO> getHouseInfos(List<Long> ids);

    /**
     * 按城市统计上架房源数
     */
    Long countUpHouseByCity(Long cityId);

    /**
     * 清理房源详情及对应城市的上架统计缓存
     */
    Boolean evictHouseCache(Long id);

    /**
     * 全量刷新房源缓存（清空本地 Caffeine + Redis house:* 并预热字典与全国统计）
     */
    Boolean refreshAllCache();

    /** 按编号列表或独占游标批量读取上架详情，两种条件二选一。 */
    List<HouseDetailVO> loadUpDetails(List<Long> ids, Long afterId);
}
