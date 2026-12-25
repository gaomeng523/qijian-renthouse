package com.meng.menghouseservice.house.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.benmanes.caffeine.cache.Cache;
import com.meng.mengadminapi.config.domain.dto.DictionaryDataDTO;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseservice.house.domain.entity.House;
import com.meng.menghouseservice.house.mapper.HouseMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HouseInfoTest {

    @Mock
    private HouseMapper mapper;
    @Mock
    private Cache<String, Object> cache;
    @Captor
    private ArgumentCaptor<Wrapper<House>> query;
    @InjectMocks
    private HouseServiceImpl service;

    @Test
    void skipsMissingIds() {
        assertThat(service.getHouseInfos(null)).isEmpty();
        assertThat(service.getHouseInfos(List.of())).isEmpty();
        assertThat(service.getHouseInfos(Collections.singletonList(null))).isEmpty();
        verifyNoInteractions(mapper, cache);
    }

    @Test
    void loadsAllStatusesAndSharesDictionaryAcrossBatch() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), House.class);
        House up = house(1L, "UP");
        when(mapper.selectList(any())).thenReturn(List.of(up, house(2L, "RENTING"), house(3L, "DOWN")));
        when(cache.getIfPresent(HouseConstants.CACHE_HOUSE_DICT_KEY)).thenReturn(Map.of(
                HouseConstants.DICT_ROOM_NUM, List.of(dict("one", "1居")),
                HouseConstants.DICT_RENT_TYPE, List.of(dict("whole", "整租"))));

        List<HouseInfoDTO> rows = service.getHouseInfos(List.of(1L, 2L, 3L));

        verify(mapper).selectList(query.capture());
        assertThat(query.getValue().getSqlSegment()).contains("id IN", "is_deleted =").doesNotContain("status");
        verify(cache).getIfPresent(HouseConstants.CACHE_HOUSE_DICT_KEY);
        assertThat(rows).extracting(HouseInfoDTO::getStatus).containsExactly("UP", "RENTING", "DOWN");
        assertThat(rows).allSatisfy(info -> {
            assertThat(info.getRegionId()).isEqualTo(11L);
            assertThat(info.getRegionName()).isEqualTo("西湖区");
            assertThat(info.getCommunityName()).isEqualTo("绿城桂花园");
            assertThat(info.getArea()).isEqualByComparingTo("48");
            assertThat(info.getRoomNumName()).isEqualTo("1居");
            assertThat(info.getRentTypeName()).isEqualTo("整租");
        });
        when(mapper.selectById(1L)).thenReturn(up);
        assertThat(service.getHouseInfo(1L)).isEqualTo(rows.get(0));
    }

    private House house(Long id, String status) {
        House row = new House();
        row.setId(id);
        row.setStatus(status);
        row.setRegionId(11L);
        row.setRegionName("西湖区");
        row.setCommunityName("绿城桂花园");
        row.setArea(new BigDecimal("48"));
        row.setRoomNum("one");
        row.setRentType("whole");
        return row;
    }

    private DictionaryDataDTO dict(String key, String value) {
        DictionaryDataDTO dto = new DictionaryDataDTO();
        dto.setDataKey(key);
        dto.setValue(value);
        return dto;
    }
}
