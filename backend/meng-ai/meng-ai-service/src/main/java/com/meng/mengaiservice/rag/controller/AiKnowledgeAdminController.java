package com.meng.mengaiservice.rag.controller;

import com.meng.mengaiservice.rag.domain.dto.KnowledgeSaveDTO;
import com.meng.mengaiservice.rag.domain.dto.RetrievalQueryDTO;
import com.meng.mengaiservice.rag.domain.vo.KnowledgeDocVO;
import com.meng.mengaiservice.rag.domain.vo.RetrievalResultVO;
import com.meng.mengaiservice.rag.service.IHybridRetrievalService;
import com.meng.mengaiservice.rag.service.IKnowledgeService;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengaiservice.monitor.service.IMonitorService;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 管理端知识库维护与召回调试。 */
@RestController
@RequestMapping("/admin/knowledge")
public class AiKnowledgeAdminController {

    @Resource
    private IKnowledgeService knowledgeService;

    @Resource
    private IMonitorService monitor;

    @Resource
    private TokenService tokenService;

    @Resource
    private IHybridRetrievalService retrievalService;

    /** 查看文档、分类、状态及切片数量。 */
    @GetMapping("/list")
    public R<BasePageVO<KnowledgeDocVO>> list(@Validated BasePageReqDTO page) {
        return R.ok(knowledgeService.list(page));
    }

    /** 空库初始化，非空时重新同步现有向量，返回新增篇数。 */
    @PostMapping("/init")
    public R<Integer> initialize() {
        return R.ok(knowledgeService.initialize());
    }

    /** 保存或停用文档，返回文档主键。 */
    @PostMapping("/save")
    public R<Long> save(@RequestBody @Validated KnowledgeSaveDTO req) {
        return R.ok(knowledgeService.save(req));
    }

    /** 移除指定文档和切片。 */
    @DeleteMapping("/{docId}")
    public R<Boolean> delete(@PathVariable("docId") Long docId) {
        knowledgeService.delete(docId);
        return R.ok(true);
    }

    /** 测试问题召回并返回分数对比及耗时。 */
    @PostMapping("/debug-retrieve")
    public R<RetrievalResultVO> debugRetrieve(@RequestBody @Validated RetrievalQueryDTO req) {
        InvocationTrace trace = new InvocationTrace("RAG_DEBUG", tokenService.getLoginUser().getUserId(), null);
        try {
            var result = retrievalService.retrieve(req.getQuery(), req.getTopK());
            trace.addEmbedding(result.getEmbeddingTokens());
            trace.addRerank(result.getRerankTokens());
            trace.getRow().setModelName(result.isDenseAvailable() || result.isReranked() ? "embedding/rerank" : "mysql");
            trace.getRow().setRagHitCount(result.getHits().size());
            if (!result.isDenseAvailable() || !result.isReranked()) {
                trace.fallback("使用关键词检索或融合排序");
            }
            return R.ok(result);
        } catch (RuntimeException e) {
            trace.fail(e);
            throw e;
        } finally {
            monitor.finish(trace);
        }
    }
}
