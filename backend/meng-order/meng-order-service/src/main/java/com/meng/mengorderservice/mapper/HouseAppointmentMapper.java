package com.meng.mengorderservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.mengorderservice.domain.entity.HouseAppointment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface HouseAppointmentMapper extends BaseMapper<HouseAppointment> {

    /**
     * 锁定房源后校验状态和重复预约，避免同一时段并发提交
     */
    @Select("SELECT id, title, landlord_id, status FROM house WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    HouseInfoDTO selectHouseForUpdate(@Param("id") Long id);

    @Update("UPDATE house_appointment SET status = #{status} WHERE id = #{id} AND status = #{oldStatus}")
    int updateStatus(@Param("id") Long id, @Param("oldStatus") String oldStatus, @Param("status") String status);
}
