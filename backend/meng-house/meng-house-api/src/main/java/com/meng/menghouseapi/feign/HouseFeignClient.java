package com.meng.menghouseapi.feign;

import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseapi.domain.dto.HouseSearchReqDTO;
import com.meng.menghouseapi.domain.dto.HouseStatusReqDTO;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 房源服务内部 Feign 接口
 */
@FeignClient(contextId = "houseFeignClient", value = "meng-house")
public interface HouseFeignClient {

    /**
     * 根据房源 ID 查询房源基础信息
     */
    @GetMapping("/info")
    R<HouseInfoDTO> getHouseInfo(@RequestParam("id") Long id);

    /**
     * 更新房源上下架状态
     */
    @PostMapping("/update_status")
    R<Boolean> updateHouseStatus(@RequestBody @Validated HouseStatusReqDTO reqDTO);

    /**
     * 租约状态变更后清理房源缓存
     */
    @PostMapping("/cache/evict")
    R<Boolean> evictHouseCache(@RequestParam("id") Long id);

    /**
     * 统计某城市当前上架房源数量
     */
    @GetMapping("/city_count")
    R<Long> countUpHouseByCity(@RequestParam(value = "cityId", required = false) Long cityId);

    /**
     * C端房源筛选分页查询（仅返回上架 UP 房源）
     */
    @PostMapping("/nologin/list")
    R<BasePageVO<HouseListItemVO>> searchList(@RequestBody @Validated HouseSearchReqDTO reqDTO);

    /** 批量查询未删除房源的基础信息，包含下架和出租中的房源。 */
    @PostMapping("/internal/infos")
    R<List<HouseInfoDTO>> getHouseInfos(@RequestBody(required = false) List<Long> ids);

    /** 按编号批量读取上架详情，单条传一个编号，空结果表示不可见。 */
    @PostMapping("/internal/up-details")
    R<List<HouseDetailVO>> upDetails(@RequestBody List<Long> ids);

    /** 按主键升序拉取游标之后的上架房源，每批至多 50 套。 */
    @GetMapping("/internal/up-scan")
    R<List<HouseDetailVO>> scanUp(@RequestParam("afterId") Long afterId);
}
