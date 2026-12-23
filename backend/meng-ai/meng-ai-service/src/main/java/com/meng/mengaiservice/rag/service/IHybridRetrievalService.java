package com.meng.mengaiservice.rag.service;

import com.meng.mengaiservice.rag.domain.vo.RetrievalResultVO;

/** 管理端调试与对话引用共用的检索入口。 */
public interface IHybridRetrievalService {

    /** 召回并精排问题的前 topK 个有效切片，包含原文出处与各阶段得分。 */
    RetrievalResultVO retrieve(String query, int topK);
}
