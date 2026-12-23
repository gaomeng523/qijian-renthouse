package com.meng.mengaiservice.rag.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 召回测试请求 */
@Data
public class RetrievalQueryDTO {

    /** 测试问题，不能为空 */
    @NotBlank(message = "请输入测试问题")
    @Size(max = 512)
    private String query;

    /** 最终返回条数，默认 4，最多 20 */
    @NotNull
    @Min(1)
    @Max(20)
    private Integer topK = 4;
}
