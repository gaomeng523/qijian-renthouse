package com.meng.mengaiservice.sync.service;

import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 为全量和增量索引生成统一的房源向量文本。把字典码还原成租客会使用的中文，
 * 把面积、租金连同单位写进描述，让“近地铁的整租两居”等表达能与房源特征匹配。
 * 精确过滤另用结构化字段，这里不主动拼接房东姓名或联系方式。
 */
public final class HouseTextBuilder {

    // 与 05-house-schema-and-dict.sql 保持一致，仅用于字典服务未返回中文的情况
    private static final Map<String, String> DEFAULT_NAMES = Map.ofEntries(
            Map.entry("whole", "整租"),
            Map.entry("shared", "合租"), Map.entry("trouble_free", "省心租"), Map.entry("apartment", "公寓"),
            Map.entry("individual", "个人房源"), Map.entry("one", "1居"), Map.entry("two", "2居"),
            Map.entry("three", "3居"), Map.entry("four", "4居"), Map.entry("more", "4居以上"),
            Map.entry("east", "东"), Map.entry("west", "西"), Map.entry("south", "南"),
            Map.entry("north", "北"), Map.entry("subway", "近地铁"), Map.entry("with_elevator", "有电梯"),
            Map.entry("residential", "民水民电"), Map.entry("high_decoration", "精装修"), Map.entry("central_heating", "集中供暖"),
            Map.entry("soft", "沙发"), Map.entry("washer", "洗衣机"), Map.entry("heater", "热水器"),
            Map.entry("broadband", "宽带"), Map.entry("icebox", "冰箱"), Map.entry("hood", "油烟机"),
            Map.entry("gas", "燃气灶"), Map.entry("cook", "可做饭"), Map.entry("tv", "电视"),
            Map.entry("aircondition", "空调"), Map.entry("wardrobe", "衣柜"), Map.entry("bed", "床"),
            Map.entry("toilet", "卫生间"), Map.entry("smartlock", "智能门锁"), Map.entry("balcony", "阳台"),
            Map.entry("heating", "暖气")
    );

    private HouseTextBuilder() {
    }

    /** 生成房源向量输入，优先采用后台最新字典名称，未知项保留键名。 */
    public static String build(HouseDetailVO house) {
        // 按位置、标题、户型价格、特色与设施分组，保留字段含义，让数字能对应到具体属性。
        return String.join(" | ",
                value(house.getCityName()) + value(house.getRegionName()) + " " + value(house.getCommunityName()),
                value(house.getTitle()),
                label(house.getRentTypeName(), house.getRentType()) + " "
                        + label(house.getRoomNumName(), house.getRoomNum())
                        + (house.getArea() == null ? "" : " 面积" + house.getArea().toPlainString() + "平")
                        + " 朝向" + label(house.getPositionName(), house.getPosition())
                        + (house.getPrice() == null ? "" : " 月租" + house.getPrice().toPlainString() + "元"),
                "特色标签：" + labels(house.getTagNames(), house.getTags()),
                "配套设施：" + labels(house.getDeviceNames(), house.getDevices()),
                "描述：" + value(house.getDescription()));
    }

    private static String value(String text) {
        return StringUtils.trimToEmpty(text);
    }

    private static String label(String name, String key) {
        // 字典服务有时会原样返回键名，这也视为未翻译。内置表未收录的新码保留原值。
        if (StringUtils.isNotBlank(name) && !name.equals(key)) {
            return name;
        }
        return DEFAULT_NAMES.getOrDefault(value(key), value(key));
    }

    private static String labels(List<String> names, List<String> keys) {
        List<String> values = names == null || names.isEmpty() ? keys : names;
        return values == null ? "" : values.stream().filter(Objects::nonNull)
                .filter(StringUtils::isNotBlank).map(item -> DEFAULT_NAMES.getOrDefault(item, item))
                // 先翻译再去重，使同时出现的 subway 和“近地铁”只占一项。
                .distinct().collect(Collectors.joining("、"));
    }
}
