package com.meng.mengaiservice.rag.service;

import com.meng.mengaiservice.rag.domain.dto.KnowledgeSaveDTO;
import com.meng.mengaiservice.rag.domain.vo.KnowledgeDocVO;
import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import com.meng.mengcommondomain.domain.vo.BasePageVO;

/** 管理端知识文档维护。 */
public interface IKnowledgeService {

    /** 按更新时间倒序分页。 */
    BasePageVO<KnowledgeDocVO> list(BasePageReqDTO page);

    /** 保存完整文档，返回文档编号。 */
    Long save(KnowledgeSaveDTO req);

    /** 删除文档、切片与对应向量。 */
    void delete(Long id);

    /** 空库导入内置文档，已有数据时只同步索引，返回新增篇数。 */
    int initialize();
}
