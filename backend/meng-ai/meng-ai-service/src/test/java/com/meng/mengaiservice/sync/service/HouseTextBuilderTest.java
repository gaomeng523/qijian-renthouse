package com.meng.mengaiservice.sync.service;

import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 中文字典、价格单位与隐私字段测试。 */
class HouseTextBuilderTest {

    @Test
    void rendersTranslatedFieldsWithoutContact() {
        HouseDetailVO row = new HouseDetailVO();
        row.setCityName("深圳市");
        row.setRegionName("南山区");
        row.setCommunityName("阳光花园");
        row.setTitle("采光好");
        row.setRentType("whole");
        row.setRentTypeName("整租");
        row.setRoomNumName("2居");
        row.setPositionName("南");
        row.setPrice(new BigDecimal("3200.00"));
        row.setArea(new BigDecimal("42.5"));
        row.setTagNames(List.of("近地铁", "有电梯"));
        row.setDeviceNames(List.of("可做饭", "洗衣机"));
        row.setDescription("安静");
        row.setLandlordPhone("不应输出");
        assertThat(HouseTextBuilder.build(row)).contains("深圳市南山区 阳光花园", "采光好", "整租 2居",
                "面积42.5平", "朝向南", "月租3200.00元", "近地铁、有电梯", "可做饭、洗衣机", "安静")
                .doesNotContain("不应输出", "whole");
    }

    @Test
    void toleratesMissingOptionalFields() {
        HouseDetailVO row = new HouseDetailVO();
        row.setDevices(List.of("washer", "custom"));
        row.setRentType("whole");
        row.setRoomNum("two");
        row.setPosition("south");
        row.setTags(List.of("subway"));
        assertThat(HouseTextBuilder.build(row)).contains("洗衣机、custom", "整租 2居", "朝向南", "近地铁").doesNotContain("null");
    }
}
