package com.meng.mengaiservice.rag.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;

/** 管理端文档列表项及编辑原文 */
@Data
public class KnowledgeDocVO {

    /** 文档编号 */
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

    /** 更新时间，北京时间 yyyy-MM-dd HH:mm:ss */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
