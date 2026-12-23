package com.meng.mengaiservice.rag.service.impl;

import com.meng.mengaiservice.rag.domain.vo.RetrievalHitVO;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 召回乱序、失效点过滤、融合与重排测试。 */
class HybridRetrievalServiceImplTest {

    private RetrievalHitVO row(long id) {
        RetrievalHitVO hit = new RetrievalHitVO();
        hit.setPointUuid("p" + id);
        hit.setChunkId(id);
        return hit;
    }

    @Test
    void combinesBothRanksAndSkipsStalePoints() {
        Map<String, Double> dense = new LinkedHashMap<>();
        dense.put("p1", 0.93);
        dense.put("p2", 0.81);
        dense.put("deleted", 0.7);
        RetrievalHitVO keyword = row(2);
        keyword.setKeywordScore(3.2);
        var rows = HybridRetrievalServiceImpl.fuse(dense, List.of(row(2), row(1)), List.of(keyword, row(3)));
        assertThat(rows).extracting(RetrievalHitVO::getChunkId).containsExactly(2L, 1L, 3L);
        assertThat(rows.get(0).getRrfScore()).isEqualTo(1.0 / 62 + 1.0 / 61);
        assertThat(rows.get(0).getKeywordScore()).isEqualTo(3.2);
        assertThat(rows.get(0).getVectorScore()).isEqualTo(0.81);
        assertThat(rows.get(0).isKeywordHit()).isTrue();
    }

    @Test
    void preservesRrfOnMissingOrPartialScores() {
        var rows = HybridRetrievalServiceImpl.fuse(Map.of(), List.of(), List.of(row(1), row(2)));
        assertThat(HybridRetrievalServiceImpl.rank(rows, Map.of())).isFalse();
        assertThat(HybridRetrievalServiceImpl.rank(rows, Map.of(1, 0.9))).isFalse();
        assertThat(rows).extracting(RetrievalHitVO::getChunkId).containsExactly(1L, 2L);
        assertThat(rows).allMatch(hit -> hit.getRankChange() == 0 && hit.getRerankScore() == null);
    }

    @Test
    void calculatesMovementFromRrfOrder() {
        var rows = HybridRetrievalServiceImpl.fuse(Map.of(), List.of(), List.of(row(1), row(2)));
        assertThat(HybridRetrievalServiceImpl.rank(rows, Map.of(0, 0.1, 1, 0.9))).isTrue();
        assertThat(rows).extracting(RetrievalHitVO::getRankChange).containsExactly(1, -1);
        assertThat(rows.get(0).getChunkId()).isEqualTo(2L);
    }
}
