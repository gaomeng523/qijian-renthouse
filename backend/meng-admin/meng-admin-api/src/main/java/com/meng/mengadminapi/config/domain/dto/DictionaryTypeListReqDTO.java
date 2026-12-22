package com.meng.mengadminapi.config.domain.dto;

import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import lombok.Data;

/**
 * 字典类型列表DTO
 */
@Data
public class DictionaryTypeListReqDTO extends BasePageReqDTO {

    /**
     * 字典类型值
     */
    private String value;

    /**
     * 字典类型键
     */
    private String typeKey;
}
