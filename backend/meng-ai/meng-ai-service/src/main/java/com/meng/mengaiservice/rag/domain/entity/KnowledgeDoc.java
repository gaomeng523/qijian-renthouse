package com.meng.mengaiservice.rag.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.*;

/** 知识文档 */
@Data
@TableName("ai_knowledge_doc")
public class KnowledgeDoc {

    /** 文档编号 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档标题 */
    private String title;

    /** RULE 通用、DEPOSIT 押金、REPAIR 维修、BILL 账单、CONTRACT 合同 */
    private String category;

    /** 未切分的 Markdown 原文 */
    private String markdownContent;

    /** 文档切片总数 */
    private Integer chunkCount;

    /** 1 启用，0 停用 */
    private Integer status;
}
