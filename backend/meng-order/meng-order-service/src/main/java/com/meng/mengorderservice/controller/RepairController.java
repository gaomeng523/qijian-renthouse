package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderservice.domain.entity.HouseRepair;
import com.meng.mengorderservice.mapper.HouseRepairMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 报修与投诉反馈控制器
 */
@RestController
@RequestMapping("/repair")
public class RepairController {

    private static final Map<String, String> TYPE_LABELS = Map.of(
            "REPAIR", "报修", "COMPLAINT", "投诉", "SUGGEST", "建议");
    private static final Map<String, String> STATUS_LABELS = Map.of(
            "PENDING", "待处理", "PROCESSING", "处理中", "RESOLVED", "已解决", "REJECTED", "已驳回");

    @Resource
    private HouseRepairMapper repairMapper;

    @Resource
    private NotificationHelper notificationHelper;

    /**
     * 提交报修 / 投诉 / 建议
     */
    @PostMapping("/submit")
    public R<Long> submit(@RequestBody SubmitReq req) {
        if (req.getUserId() == null || StringUtils.isBlank(req.getTitle()) || StringUtils.isBlank(req.getContent())) {
            throw new ServiceException("userId、title、content 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        String type = StringUtils.isNotBlank(req.getType()) ? req.getType().toUpperCase() : "REPAIR";
        if (!TYPE_LABELS.containsKey(type)) {
            throw new ServiceException("类型仅支持 REPAIR / COMPLAINT / SUGGEST", ResultCode.INVALID_PARA.getCode());
        }
        HouseRepair entity = new HouseRepair();
        entity.setUserId(req.getUserId());
        entity.setUserName(StringUtils.defaultString(req.getUserName()));
        entity.setHouseId(req.getHouseId());
        entity.setOrderId(req.getOrderId());
        entity.setType(type);
        entity.setTitle(req.getTitle());
        entity.setContent(req.getContent());
        entity.setImages(StringUtils.defaultString(req.getImages()));
        entity.setStatus("PENDING");
        repairMapper.insert(entity);
        return R.ok(entity.getId());
    }

    /**
     * 查询报修/反馈列表（租客传 userId，管理端不传查全部）
     */
    @GetMapping("/list")
    public R<List<HouseRepair>> list(
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "status", required = false) String status) {
        LambdaQueryWrapper<HouseRepair> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(HouseRepair::getUserId, userId);
        }
        if (StringUtils.isNotBlank(type)) {
            wrapper.eq(HouseRepair::getType, type.toUpperCase());
        }
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(HouseRepair::getStatus, status.toUpperCase());
        }
        wrapper.orderByDesc(HouseRepair::getCreateTime);
        return R.ok(repairMapper.selectList(wrapper));
    }

    /**
     * 管理端处理报修/反馈
     */
    @PostMapping("/handle")
    public R<Boolean> handle(@RequestBody HandleReq req) {
        if (req.getId() == null || req.getStatus() == null || !STATUS_LABELS.containsKey(req.getStatus())) {
            throw new ServiceException("无效的工单ID或状态", ResultCode.INVALID_PARA.getCode());
        }
        HouseRepair entity = repairMapper.selectById(req.getId());
        if (entity == null) {
            throw new ServiceException("工单不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        entity.setStatus(req.getStatus());
        entity.setHandleRemark(StringUtils.defaultString(req.getHandleRemark()));
        boolean updated = repairMapper.updateById(entity) > 0;
        if (updated) {
            String type = TYPE_LABELS.getOrDefault(StringUtils.defaultString(entity.getType()), "服务");
            String title = type + "工单" + STATUS_LABELS.get(req.getStatus());
            String remark = entity.getHandleRemark().trim();
            String content = entity.getTitle() + (remark.isBlank() ? "" : " · " + remark);
            notificationHelper.send(entity.getUserId(), "REPAIR", entity.getId(), title, content);
        }
        return R.ok(updated);
    }

    @Data
    public static class SubmitReq {
        private Long userId;
        private String userName;
        private Long houseId;
        private Long orderId;
        private String type;
        private String title;
        private String content;
        private String images;
    }

    @Data
    public static class HandleReq {
        private Long id;
        private String status;
        private String handleRemark;
    }
}
