package com.meng.mengaiservice.sync.service.impl;

import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证增量幂等、重建与下架交错、错误响应保护。 */
@ExtendWith(MockitoExtension.class)
class HouseVectorIndexServiceImplTest {

    private static final String COLLECTION = "renthouse_houses";
    private static final String UUID_1 = UUID.nameUUIDFromBytes("house:1".getBytes(StandardCharsets.UTF_8)).toString();

    @Mock
    private HouseFeignClient houses;

    @Mock
    private DashScopeModels models;

    @Mock
    private QdrantStore store;

    @Spy
    private AiProperties properties = new AiProperties();

    @InjectMocks
    private HouseVectorIndexServiceImpl service;

    private HouseDetailVO row() {
        HouseDetailVO house = new HouseDetailVO();
        house.setId(1L);
        house.setStatus("UP");
        return house;
    }

    @Test
    void repeatedMessagesUpsertSameId() {
        when(houses.upDetails(List.of(1L))).thenReturn(R.ok(List.of(row())));
        when(models.embed(anyString())).thenReturn(new float[1024]);
        service.sync(1L);
        service.sync(1L);
        verify(store, times(2)).upsert(eq(COLLECTION), eq(UUID_1), any(), argThat(payload ->
                payload.size() == 9 && "UP".equals(payload.get("status")) && Long.valueOf(1L).equals(payload.get("houseId"))));
    }

    @Test
    void delistingDuringRebuildWins() {
        properties.getDashscope().setApiKey(UUID.randomUUID().toString());
        when(houses.scanUp(0L)).thenReturn(R.ok(List.of(row())));
        when(houses.scanUp(1L)).thenReturn(R.ok(List.of()));
        when(houses.upDetails(List.of(1L))).thenReturn(R.ok(List.of()));
        when(store.pointIds(COLLECTION)).thenReturn(new HashSet<>(Set.of(UUID_1, "stale")));
        when(models.embed(anyString())).thenAnswer(call -> {
            service.sync(1L);
            return new float[1024];
        });
        assertThat(service.rebuild()).isZero();
        verify(store).delete(COLLECTION, List.of(UUID_1));
        verify(store).delete(COLLECTION, Set.of("stale"));
        verify(store, never()).upsert(any(), any(), any(), any());
    }

    @Test
    void failedReadDoesNotDeletePoints() {
        when(houses.upDetails(List.of(1L))).thenReturn(R.fail());
        assertThatThrownBy(() -> service.sync(1L)).isInstanceOf(ServiceException.class);
        verifyNoInteractions(store);
    }
}
