package com.meng.menghouseservice.house.controller;

import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.menghouseapi.domain.dto.*;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.menghouseservice.house.service.IHouseService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 房源管理控制器（含管理端、C端免登录查询、内部 Feign 接口）
 */
@RestController
public class HouseController implements HouseFeignClient {

    @Resource
    private IHouseService houseService;

    // ==================== 管理端接口（需鉴权） ====================

    /**
     * 新增或编辑房源
     */
    @PostMapping("/add_or_edit")
    public R<Long> addOrEdit(@RequestBody @Validated HouseAddOrEditReqDTO reqDTO) {
        return R.ok(houseService.addOrEdit(reqDTO));
    }

    /**
     * 管理端分页查询房源
     */
    @GetMapping("/admin/list")
    public R<BasePageVO<HouseListItemVO>> adminList(@Validated HouseAdminListReqDTO reqDTO) {
        return R.ok(houseService.adminList(reqDTO));
    }

    /**
     * 管理端查询房源详情
     */
    @GetMapping("/admin/detail")
    public R<HouseDetailVO> adminDetail(@RequestParam("id") Long id) {
        return R.ok(houseService.getDetail(id, true));
    }

    /**
     * 房源上下架 / 状态变更
     */
    @PostMapping("/admin/status")
    public R<Boolean> updateStatus(@RequestBody @Validated HouseStatusReqDTO reqDTO) {
        return R.ok(houseService.updateStatus(reqDTO));
    }

    /**
     * 逻辑删除房源
     */
    @DeleteMapping("/admin/delete")
    public R<Boolean> delete(@RequestParam("id") Long id) {
        return R.ok(houseService.deleteHouse(id));
    }

    /**
     * 全量刷新房源缓存（清理 house:* 并预热字典与统计）
     */
    @PostMapping("/admin/cache/refresh")
    public R<Boolean> refreshAllCache() {
        return R.ok(houseService.refreshAllCache());
    }

    // ==================== C端免登录查询接口 ====================

    /**
     * C端房源筛选分页查询（仅返回上架 UP 房源）
     */
    @Override
    public R<BasePageVO<HouseListItemVO>> searchList(HouseSearchReqDTO reqDTO) {
        return R.ok(houseService.searchList(reqDTO));
    }

    /**
     * C端房源详情（上架 UP 和出租中 RENTING 可查看，出租中仅供浏览）
     */
    @GetMapping("/nologin/detail")
    public R<HouseDetailVO> detail(@RequestParam("id") Long id) {
        return R.ok(houseService.getDetail(id, false));
    }

    // ==================== 内部 Feign 接口 ====================

    @Override
    public R<HouseInfoDTO> getHouseInfo(Long id) {
        return R.ok(houseService.getHouseInfo(id));
    }

    @Override
    public R<List<HouseInfoDTO>> getHouseInfos(List<Long> ids) {
        return R.ok(houseService.getHouseInfos(ids));
    }

    @Override
    public R<Boolean> updateHouseStatus(HouseStatusReqDTO reqDTO) {
        return R.ok(houseService.updateStatus(reqDTO));
    }

    @Override
    public R<Boolean> evictHouseCache(Long id) {
        return R.ok(houseService.evictHouseCache(id));
    }

    @Override
    public R<Long> countUpHouseByCity(Long cityId) {
        return R.ok(houseService.countUpHouseByCity(cityId));
    }

    /** 读取实时可见的指定上架房源。 */
    @Override
    public R<List<HouseDetailVO>> upDetails(List<Long> ids) {
        return R.ok(houseService.loadUpDetails(ids, null));
    }

    /** 从指定主键向后扫描一批上架房源。 */
    @Override
    public R<List<HouseDetailVO>> scanUp(Long afterId) {
        return R.ok(houseService.loadUpDetails(null, afterId));
    }
}
