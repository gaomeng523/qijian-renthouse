package com.meng.menghouseservice.house.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.benmanes.caffeine.cache.Cache;
import com.meng.mengadminapi.config.feign.DictionaryFeignClient;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseStatusReqDTO;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import com.meng.menghouseservice.house.domain.entity.House;
import com.meng.menghouseservice.house.mapper.HouseImageMapper;
import com.meng.menghouseservice.house.mapper.HouseMapper;
import com.meng.menghouseservice.house.mq.HouseVectorPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HouseDetailVisibilityTest {

    private static final String DETAIL = HouseConstants.CACHE_HOUSE_DETAIL_PREFIX + 1L;
    private static final String MISSING = HouseConstants.CACHE_HOUSE_NULL_PREFIX + 1L;

    @Mock private HouseMapper mapper;
    @Mock private HouseImageMapper images;
    @Mock private DictionaryFeignClient dictionaries;
    @Mock private HouseVectorPublisher publisher;
    @Mock private RedisService redis;
    @Mock private Cache<String, Object> cache;
    @InjectMocks private HouseServiceImpl service;

    @ParameterizedTest
    @ValueSource(strings = {"UP", "RENTING"})
    void publicAndAdminCanReadVisibleHouses(String status) {
        when(mapper.selectById(1L)).thenReturn(house(status));
        assertThat(service.getDetail(1L, true).getStatus()).isEqualTo(status);
        verify(cache, never()).put(eq(DETAIL), any());

        HouseDetailVO detail = service.getDetail(1L, false);
        assertThat(detail.getStatus()).isEqualTo(status);
        verify(cache).put(DETAIL, detail);
        when(cache.getIfPresent(DETAIL)).thenReturn(detail);
        assertThat(service.getDetail(1L, false)).isSameAs(detail);
        verify(mapper, times(2)).selectById(1L);
    }

    @Test
    void adminReadOfDownHouseDoesNotPopulatePublicCache() {
        when(mapper.selectById(1L)).thenReturn(house("DOWN"));
        assertThat(service.getDetail(1L, true).getStatus()).isEqualTo("DOWN");
        verify(cache, never()).put(eq(DETAIL), any());
        assertInvisible();
        verify(cache).put(MISSING, true);
        when(cache.getIfPresent(MISSING)).thenReturn(true);
        assertInvisible();
        verify(mapper, times(2)).selectById(1L);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"DOWN", "UNKNOWN"})
    void rejectsNonPublicCachedAdminDetailWithoutDatabaseFallback(String status) {
        when(mapper.selectById(1L)).thenReturn(house(status));
        HouseDetailVO adminDetail = service.getDetail(1L, true);
        when(cache.getIfPresent(DETAIL)).thenReturn(adminDetail);
        assertInvisible();
        verify(mapper).selectById(1L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"UP", "RENTING", "DOWN"})
    void redisHitsUseSameVisibilityRules(String status) {
        HouseDetailVO detail = new HouseDetailVO();
        detail.setStatus(status);
        when(redis.getCacheObject(eq(DETAIL), ArgumentMatchers.<TypeReference<HouseDetailVO>>any()))
                .thenReturn(detail);
        if ("DOWN".equals(status)) {
            assertInvisible();
        } else {
            assertThat(service.getDetail(1L, false)).isSameAs(detail);
        }
        verifyNoInteractions(mapper);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void missingAndDeletedHousesAreNeverVisible(boolean deleted) {
        House row = house("UP");
        row.setIsDeleted(HouseConstants.DELETED);
        when(mapper.selectById(1L)).thenReturn(deleted ? row : null);
        assertInvisible();
        verify(cache).put(MISSING, true);
        ServiceException error = assertThrows(ServiceException.class, () -> service.getDetail(1L, true));
        assertThat(error.getCode()).isEqualTo(ResultCode.DATA_NOT_FOUND.getCode());
    }

    @Test
    void statusChangeEvictsDetailAndNegativeEntriesAfterCommit() {
        House row = house("UP");
        when(mapper.selectOne(any())).thenReturn(row);
        when(mapper.updateById(row)).thenReturn(1);
        HouseStatusReqDTO req = new HouseStatusReqDTO();
        req.setId(1L);
        req.setStatus("DOWN");
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThat(service.updateStatus(req)).isTrue();
            verifyNoInteractions(cache, redis);
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            verifyEviction();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void rentalCallbackEvictsBothEntries() {
        when(mapper.selectById(1L)).thenReturn(house("RENTING"));
        service.evictHouseCache(1L);
        verifyEviction();
    }

    private void verifyEviction() {
        verify(cache).invalidate(DETAIL);
        verify(cache).invalidate(MISSING);
        verify(redis).deleteObject(DETAIL);
        verify(redis).deleteObject(MISSING);
    }

    private void assertInvisible() {
        ServiceException error = assertThrows(ServiceException.class, () -> service.getDetail(1L, false));
        assertThat(error.getMessage()).isEqualTo("房源已下架或不可见");
        assertThat(error.getCode()).isEqualTo(ResultCode.HOUSE_STATUS_ERROR.getCode());
    }

    private House house(String status) {
        House row = new House();
        row.setId(1L);
        row.setStatus(status);
        return row;
    }
}
