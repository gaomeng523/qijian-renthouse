package com.meng.mengaiservice.rag.domain.vo;

import lombok.Data;


/** 可溯源切片与各阶段得分，排名从 1 开始 */
@Data
public class RetrievalHitVO {

    /** 文档编号 */
    private Long docId;

    /** 切片编号 */
    private Long chunkId;

    /** 向量点编号，内部对齐用 */
    private String pointUuid;

    /** 来源文档标题 */
    private String docTitle;

    /** 知识库分类字典键 */
    private String category;

    /** 完整章节路径 */
    private String sectionPath;

    /** 切片原文 */
    private String content;

    /** 余弦相似度，空表示未被稠密召回 */
    private Double vectorScore;

    /** 向量排名，未命中为空 */
    private Integer vectorRank;

    /** 全文匹配分，未命中为空 */
    private Double keywordScore;

    /** 关键词排名，未命中为空 */
    private Integer keywordRank;

    /** 是否进入关键词候选 */
    private boolean keywordHit;

    /** 两路倒排秩之和，平滑常数 60 */
    private double rrfScore;

    /** 融合后、重排前名次 */
    private int rrfRank;

    /** 百炼相关度，未重排时为空 */
    private Double rerankScore;

    /** 重排后的最终名次 */
    private int finalRank;

    /** 融合名次减最终名次，正数表示上升 */
    private int rankChange;
}
