package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderservice.domain.entity.RentalBill;
import com.meng.mengorderservice.domain.entity.RentalOrder;
import com.meng.mengorderservice.mapper.RentalBillMapper;
import com.meng.mengorderservice.mapper.RentalOrderMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 租金账单控制器
 */
@RestController
@RequestMapping("/bill")
public class BillController {

    @Resource
    private RentalBillMapper billMapper;

    @Resource
    private RentalOrderMapper orderMapper;

    @Resource
    private NotificationHelper notificationHelper;

    /**
     * 查询账单列表（支持按订单、租客、状态筛选）
     */
    @GetMapping("/list")
    public R<List<RentalBill>> list(
            @RequestParam(value = "orderId", required = false) Long orderId,
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "status", required = false) String status) {
        LambdaQueryWrapper<RentalBill> wrapper = new LambdaQueryWrapper<>();
        if (orderId != null) {
            wrapper.eq(RentalBill::getOrderId, orderId);
        }
        if (tenantId != null) {
            wrapper.eq(RentalBill::getTenantId, tenantId);
        }
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(RentalBill::getStatus, status);
        }
        wrapper.orderByAsc(RentalBill::getOrderId).orderByAsc(RentalBill::getPeriodNo);
        return R.ok(billMapper.selectList(wrapper));
    }

    /**
     * 模拟支付单期账单
     */
    @PostMapping("/pay")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> pay(@RequestParam("billId") Long billId) {
        RentalBill bill = billMapper.selectById(billId);
        if (bill == null) {
            throw new ServiceException("账单不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if ("PAID".equals(bill.getStatus())) {
            throw new ServiceException(ResultCode.BILL_ALREADY_PAID);
        }
        if (!"UNPAID".equals(bill.getStatus())) {
            throw new ServiceException("当前账单不可支付：" + bill.getStatus(), ResultCode.BILL_STATUS_ERROR.getCode());
        }
        RentalOrder order = orderMapper.selectForUpdate(bill.getOrderId());
        if (order == null || !"ACTIVE".equals(order.getStatus())) {
            throw new ServiceException("租约已失效，无法支付账单", ResultCode.ORDER_STATUS_ERROR.getCode());
        }
        boolean updated = billMapper.update(null, new LambdaUpdateWrapper<RentalBill>()
                .eq(RentalBill::getId, billId)
                .eq(RentalBill::getStatus, "UNPAID")
                .set(RentalBill::getStatus, "PAID")
                .set(RentalBill::getPayTime, LocalDateTime.now())) > 0;
        if (!updated) {
            throw new ServiceException(ResultCode.BILL_STATUS_ERROR);
        }
        notificationHelper.send(bill.getTenantId(), "BILL", bill.getId(),
                "账单支付成功", bill.getBillTitle() + "（" + bill.getAmount() + " 元）已支付成功");
        return R.ok(true);
    }
}
