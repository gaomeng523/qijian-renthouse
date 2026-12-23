package com.meng.mengaiservice.rag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengaiservice.rag.chunker.MarkdownHierarchyChunker;
import com.meng.mengaiservice.rag.domain.dto.KnowledgeSaveDTO;
import com.meng.mengaiservice.rag.domain.entity.KnowledgeChunk;
import com.meng.mengaiservice.rag.domain.entity.KnowledgeDoc;
import com.meng.mengaiservice.rag.domain.vo.KnowledgeDocVO;
import com.meng.mengaiservice.rag.mapper.KnowledgeChunkMapper;
import com.meng.mengaiservice.rag.mapper.KnowledgeDocMapper;
import com.meng.mengaiservice.rag.service.IKnowledgeService;
import com.meng.mengcommoncore.domain.dto.BasePageDTO;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import com.meng.mengcommondomain.domain.vo.BasePageVO;
import com.meng.mengcommondomain.exception.ServiceException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 管理知识文档从切片到向量入库的生命周期。MySQL 事务内整体替换正文和切片，
 * 提交后再访问百炼及 Qdrant，避免网络等待延长行锁持有时间。外部同步失败时关键词检索仍可用，
 * 向量命中则通过当前切片 UUID 回表，隔离尚未清理的旧版本。
 */
@Slf4j
@Service
public class KnowledgeServiceImpl implements IKnowledgeService {

    @Resource
    private KnowledgeDocMapper docMapper;

    @Resource
    private KnowledgeChunkMapper chunkMapper;

    @Resource
    private MarkdownHierarchyChunker chunker;

    @Resource
    private TransactionTemplate transaction;

    @Resource
    private AiProperties properties;

    @Resource
    private DashScopeModels models;

    @Resource
    private QdrantStore store;

    /** 返回真实总数与稳定分页结果。 */
    @Override
    public BasePageVO<KnowledgeDocVO> list(BasePageReqDTO page) {
        Integer size = page.getPageSize();
        Integer number = page.getPageNo();
        if (size == null || size < 1 || size > 100 || number == null || number < 1
                || (long) (number - 1) * size > Integer.MAX_VALUE) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        int count = Math.toIntExact(docMapper.selectCount(null));
        BasePageVO<KnowledgeDocVO> result = new BasePageVO<>();
        result.setTotals(count);
        result.setTotalPages(BasePageDTO.calculateTotalPages(count, size));
        result.setList(docMapper.page(page.getOffset(), size));
        return result;
    }

    /** 事务提交后才访问百炼及 Qdrant。 */
    @Override
    public synchronized Long save(KnowledgeSaveDTO req) {
        List<String> stale = new ArrayList<>();
        // 1. 在事务中收集旧点编号，回滚时不会执行后面的外部删除。
        KnowledgeDoc doc = transaction.execute(status -> persist(req, stale));
        // 2. 新版本已提交，按旧 UUID 清理后再写入新点。
        sync(List.of(doc), stale, false);
        return doc.getId();
    }

    /** 先移除数据库版本，再按旧点编号清理向量。 */
    @Override
    public synchronized void delete(Long id) {
        List<String> stale = new ArrayList<>();
        transaction.executeWithoutResult(status -> {
            removeChunks(id, stale);
            if (docMapper.deleteById(id) != 1) {
                throw new ServiceException(ResultCode.DATA_NOT_FOUND);
            }
        });
        sync(List.of(), stale, false);
    }

    /** 一键初始化或修复向量，已有文档绝不被种子数据覆盖。 */
    @Override
    public synchronized int initialize() {
        // 1. 四篇文档在同一事务内初始化
        int added = transaction.execute(status -> {
            if (docMapper.selectCount(null) > 0) {
                return 0;
            }
            for (String category : List.of("DEPOSIT", "REPAIR", "BILL", "CONTRACT")) {
                try {
                    String text = new ClassPathResource("knowledge/" + category + ".md")
                            .getContentAsString(StandardCharsets.UTF_8);
                    KnowledgeSaveDTO req = new KnowledgeSaveDTO();
                    req.setTitle(text.lines().findFirst().orElseThrow().substring(2).strip());
                    req.setCategory(category);
                    req.setMarkdownContent(text);
                    persist(req, new ArrayList<>());
                } catch (IOException e) {
                    throw new ServiceException("读取内置文档失败 " + category);
                }
            }
            return 4;
        });
        // 2. 可在密钥配置或向量库恢复后重新执行
        sync(docMapper.selectList(null), List.of(), true);
        return added;
    }

    private KnowledgeDoc persist(KnowledgeSaveDTO req, List<String> stale) {
        // 1. 拒绝仅有标题的文档
        var slices = chunker.split(req.getTitle(), req.getMarkdownContent());
        if (slices.isEmpty()) {
            throw new ServiceException("请填写章节正文", ResultCode.INVALID_PARA.getCode());
        }
        KnowledgeDoc doc = new KnowledgeDoc();
        BeanUtils.copyProperties(req, doc);
        doc.setChunkCount(slices.size());
        // 2. 更换整个文档版本，记录提交后需要删除的旧点
        if (doc.getId() == null) {
            if (docMapper.insert(doc) != 1) {
                throw new ServiceException(ResultCode.FAILED);
            }
        } else {
            removeChunks(doc.getId(), stale);
            if (docMapper.updateById(doc) != 1) {
                throw new ServiceException(ResultCode.FAILED);
            }
        }
        // 3. 新版本分配独立 UUID，离线旧点无法通过回表校验
        int index = 0;
        for (var slice : slices) {
            KnowledgeChunk chunk = new KnowledgeChunk();
            chunk.setDocId(doc.getId());
            chunk.setChunkIndex(index++);
            // 编辑可能改变切点，同一序号的正文也可能完全不同，因此不能按文档号和序号复用旧点。
            chunk.setPointUuid(UUID.randomUUID().toString());
            chunk.setSectionPath(slice.sectionPath());
            chunk.setContent(slice.content());
            chunk.setTokenEstimate((slice.content().length() + 1) / 2);
            if (chunkMapper.insert(chunk) != 1) {
                throw new ServiceException(ResultCode.FAILED);
            }
        }
        return doc;
    }

    private LambdaQueryWrapper<KnowledgeChunk> chunks(Long id) {
        return new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, id);
    }

    private void removeChunks(Long id, List<String> stale) {
        // 先锁住文档行再收集旧点，避免并发修改在读取与删除切片之间换掉版本。
        if (docMapper.lock(id) == null) {
            throw new ServiceException(ResultCode.DATA_NOT_FOUND);
        }
        chunkMapper.selectList(chunks(id)).forEach(chunk -> stale.add(chunk.getPointUuid()));
        chunkMapper.delete(chunks(id));
    }

    private void sync(List<KnowledgeDoc> docs, List<String> stale, boolean full) {
        String name = properties.getQdrant().getKnowledge();
        try {
            // 1. 删除或停用无需调用模型
            store.delete(name, stale);
            if (!properties.getDashscope().configured() || docs.isEmpty()) {
                return;
            }
            store.ensure(name);
            // 只有全量修复才以集合全部点为待清理集合。单篇更新无权推断其他文档是否失效。
            Set<String> orphan = full ? store.pointIds(name) : new HashSet<>();
            // 2. 回读当前版本，重建成功后清理孤立向量
            for (KnowledgeDoc doc : docs) {
                if (doc.getStatus() != 1) {
                    continue;
                }
                for (KnowledgeChunk chunk : chunkMapper.selectList(chunks(doc.getId()))) {
                    // 把文档标题和继承的章节路径拼入向量输入，让“七日内退还”等省略主语的正文也带有押金等主题信息。
                    String text = "【" + doc.getTitle() + " - " + chunk.getSectionPath() + "】\n" + chunk.getContent();
                    store.upsert(name, chunk.getPointUuid(), models.embed(text),
                            Map.of("docId", doc.getId(), "chunkId", chunk.getId(), "docTitle", doc.getTitle(),
                                    "category", doc.getCategory(), "sectionPath", chunk.getSectionPath(), "status", 1));
                    orphan.remove(chunk.getPointUuid());
                }
            }
            // 集合差集只剩未被当前启用切片认领的点。中途异常会跳过这一步，避免误删尚未处理的有效点。
            store.delete(name, orphan);
        } catch (RuntimeException e) {
            log.warn("知识库已落库，向量同步失败，可通过初始化接口修复，原因={}", e.getClass().getSimpleName());
        }
    }
}
