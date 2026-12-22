package com.meng.menghouseapi.domain.dto;

import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端房源分页查询 DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HouseAdminListReqDTO extends BasePageReqDTO {

    /**
     * 关键词（模糊匹配标题/小区/地址）
     */
    private String keyword;

    /**
     * 城市ID
     */
    private Long cityId;

    /**
     * 租房类型
     */
    private String rentType;

    /**
     * 居室
     */
    private String roomNum;

    /**
     * 状态：UP / DOWN / RENTING
     */
    private String status;
}
