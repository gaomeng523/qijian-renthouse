package com.meng.mengaiservice.sync.controller;

import com.meng.mengaiservice.sync.domain.vo.HouseIndexStatusVO;
import com.meng.mengaiservice.sync.service.IHouseVectorIndexService;
import com.meng.mengcommondomain.domain.R;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 管理端房源索引维护。 */
@RestController
@RequestMapping("/admin/house-index")
public class HouseIndexController {

    @Resource
    private IHouseVectorIndexService indexService;

    /** 全量同步，返回成功写入房源数。 */
    @PostMapping("/rebuild")
    public R<Integer> rebuild() {
        return R.ok(indexService.rebuild());
    }

    /** 查询上架数量、点数与同步状态。 */
    @GetMapping("/status")
    public R<HouseIndexStatusVO> status() {
        return R.ok(indexService.status());
    }
}
