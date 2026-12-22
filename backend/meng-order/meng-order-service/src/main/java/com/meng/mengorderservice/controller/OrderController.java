package com.meng.mengorderservice.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderservice.domain.entity.RentalBill;
import com.meng.mengorderservice.domain.entity.RentalOrder;
import com.meng.mengorderservice.mapper.RentalBillMapper;
import com.meng.mengorderservice.mapper.RentalOrderMapper;
import com.meng.mengorderservice.service.NotificationHelper;
import jakarta.annotation.Resource;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 租赁订单与电子签约控制器
 */
@Slf4j
@RestController
@RequestMapping("/rental")
public class OrderController {

    @Resource
    private RentalOrderMapper orderMapper;

    @Resource
    private RentalBillMapper billMapper;

    @Resource
    private HouseFeignClient houseFeignClient;

    @Resource
    private NotificationHelper notificationHelper;

    /**
     * 创建租赁订单（待支付）
     */
    @PostMapping("/create")
    @Transactional(rollbackFor = Exception.class)
    public R<RentalOrder> create(@RequestBody CreateOrderReq req) {
        if (req.getHouseId() == null || req.getTenantId() == null) {
            throw new ServiceException("houseId 和 tenantId 不能为空", ResultCode.INVALID_PARA.getCode());
        }
        int months = (req.getLeaseMonths() == null || req.getLeaseMonths() < 1) ? 12 : req.getLeaseMonths();
        LocalDate start = req.getStartDate() != null ? req.getStartDate() : LocalDate.now();
        LocalDate end = start.plusMonths(months);

        HouseInfoDTO house = fetchHouseInfo(req.getHouseId());
        if (house == null) {
            throw new ServiceException("房源不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if (!HouseConstants.STATUS_UP.equals(house.getStatus())) {
            throw new ServiceException("该房源当前不可签约，状态：" + house.getStatus(), ResultCode.HOUSE_STATUS_ERROR.getCode());
        }

        BigDecimal monthlyRent = house.getPrice();
        BigDecimal deposit = req.getDeposit() != null ? req.getDeposit() : monthlyRent;
        if (deposit.signum() < 0) {
            throw new ServiceException("押金不能为负数", ResultCode.INVALID_PARA.getCode());
        }
        BigDecimal totalAmount = deposit.add(monthlyRent);

        RentalOrder order = new RentalOrder();
        order.setOrderNo("RH" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        order.setHouseId(house.getId());
        order.setHouseTitle(house.getTitle());
        order.setHouseAddress(house.getAddress());
        order.setTenantId(req.getTenantId());
        order.setTenantName(StringUtils.defaultString(req.getTenantName()));
        order.setTenantPhone(StringUtils.defaultString(req.getTenantPhone()));
        order.setLandlordId(house.getLandlordId());
        order.setMonthlyRent(monthlyRent);
        order.setDeposit(deposit);
        order.setLeaseMonths(months);
        order.setTotalAmount(totalAmount);
        order.setStartDate(start);
        order.setEndDate(end);
        order.setStatus("PENDING_PAY");
        order.setContractRemark(StringUtils.defaultString(req.getContractRemark()));
        if (orderMapper.insert(order) != 1) {
            throw new ServiceException("创建租赁订单失败");
        }

        notificationHelper.send(order.getTenantId(), "ORDER", order.getId(),
                "租赁订单已创建", "订单 " + order.getOrderNo() + " 创建成功，首期应付 " + totalAmount + " 元");
        return R.ok(order);
    }

    /**
     * 模拟支付并完成签约（自动将房源改为 RENTING，并生成各期租金账单）
     */
    @PostMapping("/pay")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> pay(@RequestParam("orderId") Long orderId) {
        RentalOrder order = orderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if ("ACTIVE".equals(order.getStatus())) {
            throw new ServiceException(ResultCode.ORDER_ALREADY_PAID);
        }
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不可支付：" + order.getStatus(), ResultCode.ORDER_STATUS_ERROR.getCode());
        }

        if (order.getDeposit().signum() < 0) {
            throw new ServiceException("押金不能为负数，请重新下单", ResultCode.INVALID_PARA.getCode());
        }

        // 只有仍在上架的房源才能签约，同一房源只能有一笔订单占用成功
        updateHouseStatus(order.getHouseId(), HouseConstants.STATUS_UP, HouseConstants.STATUS_RENTING);

        LocalDateTime now = LocalDateTime.now();
        order.setStatus("ACTIVE");
        order.setPayTime(now);
        if (orderMapper.updateById(order) != 1) {
            throw new ServiceException("订单支付失败");
        }

        // 生成分期租金账单（第 1 期标记为已支付，其余期为未支付）
        for (int i = 1; i <= order.getLeaseMonths(); i++) {
            RentalBill bill = new RentalBill();
            bill.setOrderId(order.getId());
            bill.setOrderNo(order.getOrderNo());
            bill.setHouseId(order.getHouseId());
            bill.setTenantId(order.getTenantId());
            bill.setPeriodNo(i);
            bill.setBillTitle(i == 1 ? "第1期租金（含押金" + order.getDeposit() + "元）" : "第" + i + "期租金");
            bill.setAmount(i == 1 ? order.getTotalAmount() : order.getMonthlyRent());
            bill.setDueDate(order.getStartDate().plusMonths(i - 1L));
            bill.setStatus(i == 1 ? "PAID" : "UNPAID");
            if (i == 1) {
                bill.setPayTime(now);
            }
            if (billMapper.insert(bill) != 1) {
                throw new ServiceException("生成租金账单失败");
            }
        }

        notificationHelper.send(order.getTenantId(), "ORDER", order.getId(),
                "签约成功", "订单 " + order.getOrderNo() + " 已支付生效，祝您入住愉快！");
        notificationHelper.send(order.getLandlordId(), "ORDER", order.getId(),
                "房源已成功签约", "房源《" + order.getHouseTitle() + "》已完成签约，订单号：" + order.getOrderNo());
        return R.ok(true);
    }

    /**
     * 取消未支付订单
     */
    @PostMapping("/cancel")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> cancel(@RequestParam("orderId") Long orderId) {
        RentalOrder order = orderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new ServiceException("仅待支付订单可取消", ResultCode.ORDER_STATUS_ERROR.getCode());
        }
        order.setStatus("CANCELLED");
        boolean updated = orderMapper.updateById(order) > 0;
        if (updated) {
            notificationHelper.send(order.getTenantId(), "ORDER", order.getId(),
                    "订单已取消", "订单 " + order.getOrderNo() + " 已取消");
        }
        return R.ok(updated);
    }

    /**
     * 办理退租（自动作废未付账单，并把房源恢复为上架 UP）
     */
    @PostMapping("/terminate")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> terminate(@RequestParam("orderId") Long orderId) {
        RentalOrder order = orderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在", ResultCode.DATA_NOT_FOUND.getCode());
        }
        if (!"ACTIVE".equals(order.getStatus())) {
            throw new ServiceException("仅租赁中的订单可办理退租", ResultCode.ORDER_STATUS_ERROR.getCode());
        }
        order.setStatus("TERMINATED");
        order.setTerminateTime(LocalDateTime.now());
        if (orderMapper.updateById(order) != 1) {
            throw new ServiceException("办理退租失败");
        }

        // 作废未支付账单
        billMapper.update(null, new LambdaUpdateWrapper<RentalBill>()
                .eq(RentalBill::getOrderId, orderId)
                .eq(RentalBill::getStatus, "UNPAID")
                .set(RentalBill::getStatus, "CANCELLED"));

        // 恢复房源上架 UP
        updateHouseStatus(order.getHouseId(), HouseConstants.STATUS_RENTING, HouseConstants.STATUS_UP);

        notificationHelper.send(order.getTenantId(), "ORDER", order.getId(),
                "退租办理完成", "订单 " + order.getOrderNo() + " 已退租，感谢您的入住！");
        notificationHelper.send(order.getLandlordId(), "ORDER", order.getId(),
                "房源已退租并重新上架", "房源《" + order.getHouseTitle() + "》已办理退租");
        return R.ok(true);
    }

    /**
     * 查询租赁订单列表
     */
    @GetMapping("/list")
    public R<List<RentalOrder>> list(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "landlordId", required = false) Long landlordId,
            @RequestParam(value = "status", required = false) String status) {
        LambdaQueryWrapper<RentalOrder> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(RentalOrder::getTenantId, tenantId);
        }
        if (landlordId != null) {
            wrapper.eq(RentalOrder::getLandlordId, landlordId);
        }
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(RentalOrder::getStatus, status);
        }
        wrapper.orderByDesc(RentalOrder::getCreateTime);
        return R.ok(orderMapper.selectList(wrapper));
    }

    /**
     * 查询租赁订单详情
     */
    @GetMapping("/detail")
    public R<RentalOrder> detail(@RequestParam("orderId") Long orderId) {
        return R.ok(orderMapper.selectById(orderId));
    }

    private HouseInfoDTO fetchHouseInfo(Long houseId) {
        R<HouseInfoDTO> resp = houseFeignClient.getHouseInfo(houseId);
        if (resp == null || resp.getCode() != ResultCode.SUCCESS.getCode()) {
            throw new ServiceException("查询房源失败，请稍后重试");
        }
        return resp.getData();
    }

    private void updateHouseStatus(Long houseId, String oldStatus, String status) {
        if (orderMapper.updateHouseStatus(houseId, oldStatus, status) != 1) {
            throw new ServiceException(ResultCode.HOUSE_STATUS_ERROR);
        }

        // 兼容历史房态与租约不一致的情况，防止重复签约或误上架
        Long active = orderMapper.selectCount(new LambdaQueryWrapper<RentalOrder>()
                .eq(RentalOrder::getHouseId, houseId)
                .eq(RentalOrder::getStatus, "ACTIVE"));
        if (active > 0) {
            throw new ServiceException("房源仍有生效中的租约，请核对租约状态", ResultCode.HOUSE_STATUS_ERROR.getCode());
        }

        // 提交后再清理房源缓存，避免其他请求回填旧状态
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    R<Boolean> resp = houseFeignClient.evictHouseCache(houseId);
                    if (resp == null || resp.getCode() != ResultCode.SUCCESS.getCode() || !Boolean.TRUE.equals(resp.getData())) {
                        log.warn("清理房源缓存失败 houseId={}", houseId);
                    }
                } catch (Exception e) {
                    log.warn("清理房源缓存失败 houseId={}: {}", houseId, e.getMessage());
                }
            }
        });
    }

    @Data
    public static class CreateOrderReq {
        private Long houseId;
        private Long tenantId;
        private String tenantName;
        private String tenantPhone;
        private BigDecimal deposit;
        private Integer leaseMonths;
        private LocalDate startDate;
        private String contractRemark;
    }
}
