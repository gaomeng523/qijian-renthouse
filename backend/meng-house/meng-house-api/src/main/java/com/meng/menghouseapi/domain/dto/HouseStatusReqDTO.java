package com.meng.menghouseapi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 房源状态变更请求 DTO
 */
@Data
public class HouseStatusReqDTO {

    /**
     * 房源ID
     */
    @NotNull(message = "房源ID不能为空")
    private Long id;

    /**
     * 目标状态：UP上架 DOWN下架 RENTING出租中
     */
    @NotBlank(message = "状态不能为空")
    private String status;
}
