package com.meng.mengaiservice.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengaiservice.rag.domain.entity.KnowledgeDoc;
import com.meng.mengaiservice.rag.domain.vo.KnowledgeDocVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 知识文档持久化与列表查询。 */
public interface KnowledgeDocMapper extends BaseMapper<KnowledgeDoc> {

    /** 按更新时间、文档编号降序分页。 */
    @Select("SELECT id, title, category, markdown_content, chunk_count, status, update_time "
            + "FROM ai_knowledge_doc ORDER BY update_time DESC, id DESC LIMIT #{offset}, #{size}")
    List<KnowledgeDocVO> page(@Param("offset") int offset, @Param("size") int size);

    /** 编辑或删除时锁定当前文档。 */
    @Select("SELECT id FROM ai_knowledge_doc WHERE id = #{id} FOR UPDATE")
    Long lock(@Param("id") Long id);
}
