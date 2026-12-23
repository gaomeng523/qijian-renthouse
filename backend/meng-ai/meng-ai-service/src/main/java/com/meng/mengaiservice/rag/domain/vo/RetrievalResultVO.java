package com.meng.mengaiservice.rag.domain.vo;

import lombok.Data;
import java.util.List;

/** 知识检索结果与耗时 */
@Data
public class RetrievalResultVO {

    /** 查询向量输入 Token 数，未报告时为零 */
    private int embeddingTokens;

    /** 重排输入 Token 数，未报告时为零 */
    private int rerankTokens;

    /** 最终前 K 条切片，未命中为空列表 */
    private List<RetrievalHitVO> hits;

    /** 全部有效候选及各阶段名次，按最终顺序排列，供管理端比较落选项 */
    private List<RetrievalHitVO> candidates;

    /** 融合去重后的候选总数 */
    private int candidateCount;

    /** 是否完成向量检索 */
    private boolean denseAvailable;

    /** 是否成功执行百炼重排 */
    private boolean reranked;

    /** 重排客户端调用耗时，含网络往返和响应解析，毫秒 */
    private long rerankElapsedMs;

    /** 含向量、关键词及重排的总耗时，毫秒 */
    private long elapsedMs;
}
