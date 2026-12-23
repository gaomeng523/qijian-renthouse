package com.meng.mengorderservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengorderservice.domain.entity.RentalOrder;
import com.meng.mengorderapi.domain.vo.LeaseSummaryVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 租约状态变更与本人摘要查询。 */
public interface RentalOrderMapper extends BaseMapper<RentalOrder> {

    /**
     * 支付、取消、退租和账单支付统一先锁定租约
     */
    @Select("SELECT * FROM rental_order WHERE id = #{id} FOR UPDATE")
    RentalOrder selectForUpdate(@Param("id") Long id);

    /**
     * 房源与租约共用业务库，状态变更和出账在同一事务中提交
     */
    @Update("UPDATE house SET status = #{status} WHERE id = #{houseId} AND is_deleted = 0 AND status = #{oldStatus}")
    int updateHouseStatus(@Param("houseId") Long houseId, @Param("oldStatus") String oldStatus,
                          @Param("status") String status);

    /** 按本人编号限定租约，不读取双方电话等无关字段。 */
    @Select("SELECT id, order_no, house_id, house_title, monthly_rent, deposit, lease_months, "
            + "start_date, end_date, status, contract_remark FROM rental_order "
            + "WHERE tenant_id = #{userId} AND status IN ('ACTIVE', 'PENDING_PAY') ORDER BY id DESC")
    List<LeaseSummaryVO> selectTenantLeases(@Param("userId") Long userId);
}
