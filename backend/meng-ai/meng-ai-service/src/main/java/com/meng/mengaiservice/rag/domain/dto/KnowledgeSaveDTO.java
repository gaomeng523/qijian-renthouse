package com.meng.mengaiservice.rag.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 新增或替换知识文档，更新须提交完整正文 */
@Data
public class KnowledgeSaveDTO {

    /** 文档编号，空表示新增 */
    @Positive
    private Long id;

    /** 展示及原文引用标题 */
    @NotBlank(message = "标题不能为空")
    @Size(max = 128)
    private String title;

    /** 分类键，通用规则、押金、维修、账单或合同 */
    @NotBlank
    @Pattern(regexp = "RULE|DEPOSIT|REPAIR|BILL|CONTRACT")
    private String category = "RULE";

    /** Markdown 完整原文 */
    @NotBlank(message = "正文不能为空")
    @Size(max = 200000)
    private String markdownContent;

    /** 1 启用检索，0 停用 */
    @NotNull
    @Min(0)
    @Max(1)
    private Integer status = 1;
}
