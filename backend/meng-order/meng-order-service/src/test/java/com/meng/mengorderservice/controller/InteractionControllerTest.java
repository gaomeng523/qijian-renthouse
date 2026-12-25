package com.meng.mengorderservice.controller;

import com.meng.mengcommondomain.domain.R;
import com.meng.menghouseapi.domain.dto.HouseInfoDTO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.mengorderservice.domain.entity.HouseBrowseHistory;
import com.meng.mengorderservice.domain.entity.HouseFavorite;
import com.meng.mengorderservice.mapper.HouseBrowseHistoryMapper;
import com.meng.mengorderservice.mapper.HouseFavoriteMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InteractionControllerTest {

    @Mock
    private HouseFavoriteMapper favorites;
    @Mock
    private HouseBrowseHistoryMapper history;
    @Mock
    private HouseFeignClient houses;
    @InjectMocks
    private InteractionController controller;

    @Test
    void enrichesDistinctFavoritesInOneBatchAndPreservesSnapshots() {
        HouseFavorite saved = new HouseFavorite();
        saved.setHouseId(2L);
        saved.setHouseTitle("收藏时的标题");
        saved.setHousePrice(BigDecimal.TEN);
        saved.setCoverImage("old.jpg");
        HouseFavorite missing = new HouseFavorite();
        missing.setHouseId(7L);
        HouseFavorite empty = new HouseFavorite();
        empty.setHouseId(2L);
        empty.setHouseTitle("  ");
        empty.setCoverImage("");
        when(favorites.selectList(any())).thenReturn(List.of(saved, missing, empty));
        when(houses.getHouseInfos(List.of(2L, 7L))).thenReturn(R.ok(List.of(house())));

        List<HouseFavorite> rows = controller.listFavorites(21L).getData();

        verify(houses).getHouseInfos(List.of(2L, 7L));
        verifyNoMoreInteractions(houses);
        assertThat(rows).containsExactly(saved, missing, empty);
        assertThat(saved.getHouseTitle()).isEqualTo("收藏时的标题");
        assertThat(saved.getHousePrice()).isEqualByComparingTo("10");
        assertThat(saved.getCurrentPrice()).isEqualByComparingTo("3200");
        assertThat(saved.getCurrentStatus()).isEqualTo("RENTING");
        assertThat(saved.getCoverImage()).isEqualTo("old.jpg");
        assertThat(saved.getRoomNumName()).isEqualTo("1居");
        assertThat(missing.getCurrentStatus()).isNull();
        assertThat(missing.getCurrentPrice()).isNull();
        assertThat(missing.getRegionName()).isNull();
        assertThat(empty.getHouseTitle()).isEqualTo("落地窗一居");
        assertThat(empty.getHousePrice()).isEqualByComparingTo("3200");
        assertThat(empty.getCoverImage()).isEqualTo("new.jpg");
    }

    @Test
    void enrichesHistoryWithoutPersistingCurrentHouseFields() {
        HouseBrowseHistory row = new HouseBrowseHistory();
        row.setHouseId(2L);
        when(history.selectList(any())).thenReturn(List.of(row));
        when(houses.getHouseInfos(List.of(2L))).thenReturn(R.ok(List.of(house())));

        assertThat(controller.listHistory(21L, 20).getData()).singleElement()
                .extracting("cityName", "regionName", "communityName", "area",
                        "roomNum", "roomNumName", "rentType", "rentTypeName")
                .containsExactly("杭州", "西湖区", "绿城桂花园", new BigDecimal("48"),
                        "one", "1居", "whole", "整租");
        assertThat(row.getCurrentPrice()).isEqualByComparingTo("3200");
        assertThat(row.getCurrentStatus()).isEqualTo("RENTING");
        verify(history).selectList(any());
        verifyNoMoreInteractions(history);
    }

    @Test
    void skipsEmptyOrMissingIds() {
        when(favorites.selectList(any())).thenReturn(List.of());
        when(history.selectList(any())).thenReturn(List.of(new HouseBrowseHistory()));
        assertThat(controller.listFavorites(21L).getData()).isEmpty();
        assertThat(controller.listHistory(21L, null).getData()).hasSize(1);
        verifyNoInteractions(houses);
    }

    @Test
    void keepsHistoryWhenHouseServiceFails() {
        HouseBrowseHistory row = new HouseBrowseHistory();
        row.setHouseId(2L);
        row.setHouseTitle("原始快照");
        when(history.selectList(any())).thenReturn(List.of(row));
        when(houses.getHouseInfos(anyList())).thenThrow(new IllegalStateException("服务不可用"))
                .thenReturn(R.fail());

        for (int i = 0; i < 2; i++) {
            assertThat(controller.listHistory(21L, 20).getData())
                    .extracting(HouseBrowseHistory::getHouseTitle).containsExactly("原始快照");
        }
    }

    private HouseInfoDTO house() {
        HouseInfoDTO info = new HouseInfoDTO();
        info.setId(2L);
        info.setCityName("杭州");
        info.setRegionName("西湖区");
        info.setCommunityName("绿城桂花园");
        info.setArea(new BigDecimal("48"));
        info.setRoomNum("one");
        info.setRoomNumName("1居");
        info.setRentType("whole");
        info.setRentTypeName("整租");
        info.setStatus("RENTING");
        info.setTitle("落地窗一居");
        info.setPrice(new BigDecimal("3200"));
        info.setCoverImage("new.jpg");
        return info;
    }
}
