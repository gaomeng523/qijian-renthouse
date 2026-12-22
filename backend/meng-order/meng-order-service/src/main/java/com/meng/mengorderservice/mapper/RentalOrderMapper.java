package com.meng.mengorderservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengorderservice.domain.entity.RentalOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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
}
