package com.meng.mengaiservice.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengaiservice.rag.chunker.MarkdownHierarchyChunker;
import com.meng.mengaiservice.rag.domain.vo.RetrievalHitVO;
import com.meng.mengaiservice.rag.mapper.KnowledgeChunkMapper;
import com.meng.mengaiservice.rag.service.impl.HybridRetrievalServiceImpl;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.meng.mengaiservice.eval.EvalRanking.Plan.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.util.ReflectionTestUtils.setField;

/** 索引与 SQL 边界为内存实现，每次融合均生成独立的可变 VO。 */
final class RagBench {
    record Chunk(long id, String category, String title, String path, String body) {
        String text() {
            return "【" + title + " - " + path + "】\n" + body;
        }

        RetrievalHitVO hit() {
            RetrievalHitVO hit = new RetrievalHitVO();
            hit.setChunkId(id);
            hit.setPointUuid(Long.toString(id));
            hit.setCategory(category);
            hit.setDocTitle(title);
            hit.setSectionPath(path);
            hit.setContent(body);
            return hit;
        }
    }

    final List<Chunk> chunks = new ArrayList<>();
    private final EvalRanking ranking;

    RagBench(EvalRanking ranking) throws IOException {
        this.ranking = ranking;
        var chunker = new MarkdownHierarchyChunker();
        for (String category : List.of("DEPOSIT", "REPAIR", "BILL", "CONTRACT")) {
            var file = new ClassPathResource("knowledge/" + category + ".md");
            String text = file.getContentAsString(StandardCharsets.UTF_8);
            String title = text.lines().findFirst().orElseThrow().substring(2).strip();
            for (var slice : chunker.split(title, text)) {
                chunks.add(new Chunk(chunks.size() + 1, category, title, slice.sectionPath(), slice.content()));
            }
        }
    }

    private List<RetrievalHitVO> hybrid(String query, Map<Chunk, Double> sparse, Map<Chunk, Double> dense) {
        var mapper = mock(KnowledgeChunkMapper.class);
        var store = mock(QdrantStore.class);
        var service = new HybridRetrievalServiceImpl();
        setField(service, "models", ranking.models);
        setField(service, "properties", ranking.properties);
        setField(service, "rerankClient", ranking.rerank);
        setField(service, "chunkMapper", mapper);
        setField(service, "store", store);

        Map<String, Double> points = new LinkedHashMap<>();
        dense.forEach((key, value) -> points.put(Long.toString(key.id), value));
        when(store.online()).thenReturn(true);
        when(store.searchKnowledge(eq(ranking.vector(query)), eq(10))).thenReturn(points);
        when(mapper.active(points.keySet())).thenReturn(dense.keySet().stream().map(Chunk::hit).toList());
        when(mapper.keywords(query, 10)).thenReturn(sparse.entrySet().stream().map(e -> {
            var hit = e.getKey().hit();
            hit.setKeywordScore(e.getValue());
            return hit;
        }).toList());
        var result = service.retrieve(query, 5);
        assertTrue(result.isDenseAvailable() && result.isReranked());
        verify(mapper).active(points.keySet());
        return result.getCandidates();
    }

    Map<String, Object> run(JsonNode sample, EvalRanking.Plan plan) {
        String query = sample.get("query").asText();
        var gold = chunks.stream().filter(c -> c.category.equals(sample.get("expectedCategory").asText())
                && c.path.contains(sample.get("expectedSection").asText())).toList();
        assertEquals(1, gold.size(), query);
        var sparse = plan == VECTOR ? null : ranking.top(chunks, Chunk::text, query, KEYWORD, 10);
        var dense = plan == KEYWORD ? null : ranking.top(chunks, Chunk::text, query, VECTOR, 10);
        var hits = plan == OURS ? hybrid(query, sparse, dense)
                : (plan == VECTOR ? dense : sparse).keySet().stream().map(Chunk::hit).toList();
        List<Long> ids = hits.stream().map(RetrievalHitVO::getChunkId).toList();
        int rank = ids.indexOf(gold.get(0).id) + 1;
        Map<String, Object> row = new TreeMap<>();
        row.put("id", sample.get("id").asText());
        row.put("gold", gold.get(0).id);
        row.put("rank", rank);
        row.put("candidates", ids);
        if (plan == OURS) {
            row.put("stages", hits.stream().map(h -> Arrays.asList(h.getChunkId(), h.getVectorRank(),
                    h.getKeywordRank(), h.getRrfRank(), h.getRrfScore(), h.getRerankScore(), h.getFinalRank())).toList());
            row.put("rrfRank", rank == 0 ? 0 : hits.get(rank - 1).getRrfRank());
        }
        return row;
    }
}
