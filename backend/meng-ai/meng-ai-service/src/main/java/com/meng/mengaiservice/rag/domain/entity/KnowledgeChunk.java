package com.meng.mengaiservice.rag.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.*;

/** 文档切片 */
@Data
@TableName("ai_knowledge_chunk")
public class KnowledgeChunk {

    /** 切片主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属文档编号 */
    private Long docId;

    /** 文档内序号，从 0 开始 */
    private Integer chunkIndex;

    /** 向量点 UUID */
    private String pointUuid;

    /** 章节路径 */
    private String sectionPath;

    /** 切片原文 */
    private String content;

    /** 按字符数估计的 Token 数 */
    private Integer tokenEstimate;
}
