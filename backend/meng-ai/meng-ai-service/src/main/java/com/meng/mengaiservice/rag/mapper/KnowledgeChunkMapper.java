package com.meng.mengaiservice.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengaiservice.rag.domain.entity.KnowledgeChunk;
import com.meng.mengaiservice.rag.domain.vo.RetrievalHitVO;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/** 检索只关联启用文档，按 UUID 核验切片版本。 */
public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunk> {

    /** 中文全文检索与短词包含匹配。 */
    List<RetrievalHitVO> keywords(@Param("query") String query, @Param("limit") int limit);

    /** 批量读取有效切片及出处。 */
    List<RetrievalHitVO> active(@Param("ids") Collection<String> ids);
}
