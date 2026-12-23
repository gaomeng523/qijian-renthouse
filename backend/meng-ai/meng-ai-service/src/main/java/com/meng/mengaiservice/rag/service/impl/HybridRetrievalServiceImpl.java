package com.meng.mengaiservice.rag.service.impl;

import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengaiservice.rag.domain.vo.RetrievalHitVO;
import com.meng.mengaiservice.rag.domain.vo.RetrievalResultVO;
import com.meng.mengaiservice.rag.mapper.KnowledgeChunkMapper;
import com.meng.mengaiservice.rag.rerank.DashScopeRerankClient;
import com.meng.mengaiservice.rag.service.IHybridRetrievalService;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 把 Qdrant 的语义近邻与 MySQL ngram 全文检索合并，兼顾同义表达和租赁专有词。
 * 余弦分数与全文相关度量纲不同，直接相加会偏向数值范围更大的一路。
 * RRF 只累加各路名次贡献，重排不可用时仍能按融合顺序返回结果。
 */
@Slf4j
@Service
public class HybridRetrievalServiceImpl implements IHybridRetrievalService {

    private static final int RRF_K = 60;

    @Resource
    private KnowledgeChunkMapper chunkMapper;

    @Resource
    private DashScopeModels models;

    @Resource
    private AiProperties properties;

    @Resource
    private QdrantStore store;

    @Resource
    private DashScopeRerankClient rerankClient;

    /** 每路至少召回 10 条，最终截取 topK 并保留初始排名。 */
    @Override
    public RetrievalResultVO retrieve(String query, int topK) {
        long start = System.nanoTime();
        if (query == null || query.isBlank() || query.length() > 512 || topK < 1 || topK > 20) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        // 1. 向量库不可用时仍执行关键词查找
        String question = query.strip();
        int limit = Math.max(10, topK);
        RetrievalResultVO result = new RetrievalResultVO();
        Map<String, Double> scores = Map.of();
        if (properties.getDashscope().configured() && store.online()) {
            try {
                scores = store.searchKnowledge(models.embed(question, result::setEmbeddingTokens), limit);
                result.setDenseAvailable(true);
            } catch (RuntimeException e) {
                log.warn("向量召回不可用，使用关键词检索，原因={}", e.getClass().getSimpleName());
            }
        }

        // 2. 按当前数据库版本核验向量点，排除已删除和停用的文档
        // 索引清理可能滞后。按点 UUID 回表只认当前启用版本，不能仅凭向量库里的状态展示旧正文。
        List<RetrievalHitVO> active = scores.isEmpty() ? List.of() : chunkMapper.active(scores.keySet());
        List<RetrievalHitVO> candidates = fuse(scores, active, chunkMapper.keywords(question, limit));
        result.setCandidateCount(candidates.size());

        // 3. 全部候选重排后再截断，保留原始名次供调试台比较
        List<String> documents = candidates.stream()
                .map(hit -> hit.getDocTitle() + " - " + hit.getSectionPath() + "\n" + hit.getContent()).toList();
        long rerankStart = System.nanoTime();
        var rerankScores = rerankClient.scores(question, documents, result::setRerankTokens);
        result.setRerankElapsedMs(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - rerankStart));
        result.setReranked(rank(candidates, rerankScores));
        result.setCandidates(candidates);
        result.setHits(candidates.stream().limit(topK).toList());
        result.setElapsedMs(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        return result;
    }

    static List<RetrievalHitVO> fuse(Map<String, Double> scores, List<RetrievalHitVO> active,
                                     List<RetrievalHitVO> keywords) {
        // 1. 按向量返回顺序恢复名次，数据库批量读取不保证顺序
        Map<String, RetrievalHitVO> byPoint = new HashMap<>();
        active.forEach(hit -> byPoint.put(hit.getPointUuid(), hit));
        Map<Long, RetrievalHitVO> merged = new LinkedHashMap<>();
        int position = 0;
        for (var point : scores.entrySet()) {
            // 先计名次再判断是否有效，回表淘汰的点仍占原排名，后面的候选不会被人为提位。
            position++;
            RetrievalHitVO hit = byPoint.get(point.getKey());
            if (hit != null) {
                hit.setVectorScore(point.getValue());
                hit.setVectorRank(position);
                // 每路贡献 1/(60 + rank)，名次从 1 开始。60 平缓头部差距，1.0 让 Java 执行浮点除法。
                hit.setRrfScore(1.0 / (RRF_K + position));
                merged.put(hit.getChunkId(), hit);
            }
        }
        // 2. 按切片主键合并两路，分数相同时保留入选顺序
        for (int i = 0; i < keywords.size(); i++) {
            RetrievalHitVO row = keywords.get(i);
            // 同一切片双路命中时复用原对象，在保留向量名次的同时累加关键词贡献。
            RetrievalHitVO hit = merged.computeIfAbsent(row.getChunkId(), ignored -> row);
            hit.setKeywordHit(true);
            hit.setKeywordRank(i + 1);
            hit.setKeywordScore(row.getKeywordScore());
            hit.setRrfScore(hit.getRrfScore() + 1.0 / (RRF_K + i + 1));
        }
        List<RetrievalHitVO> result = new ArrayList<>(merged.values());
        result.sort(Comparator.comparingDouble(RetrievalHitVO::getRrfScore).reversed());
        for (int i = 0; i < result.size(); i++) {
            result.get(i).setRrfRank(i + 1);
        }
        return result;
    }

    static boolean rank(List<RetrievalHitVO> candidates, Map<Integer, Double> scores) {
        boolean complete = !candidates.isEmpty() && scores.size() == candidates.size();
        for (int i = 0; i < candidates.size() && complete; i++) {
            complete = scores.get(i) != null && Double.isFinite(scores.get(i));
        }
        // 1. 下标对应发送时的融合顺序，必须在排序前一次性绑定全部分数。缺项就保留原序。
        if (complete) {
            for (int i = 0; i < candidates.size(); i++) {
                candidates.get(i).setRerankScore(scores.get(i));
            }
            candidates.sort(Comparator.comparing(RetrievalHitVO::getRerankScore).reversed());
        }
        // 2. 用完整候选集计算名次变化，再由调用方截取前 topK 条。
        for (int i = 0; i < candidates.size(); i++) {
            RetrievalHitVO hit = candidates.get(i);
            hit.setFinalRank(i + 1);
            // 旧名次减新名次，第 5 升到第 2 记为 +3。跳过重排时变化为 0。
            hit.setRankChange(hit.getRrfRank() - hit.getFinalRank());
        }
        return complete;
    }
}
