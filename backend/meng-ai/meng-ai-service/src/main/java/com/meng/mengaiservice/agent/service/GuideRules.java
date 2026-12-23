package com.meng.mengaiservice.agent.service;

import com.meng.mengaiservice.agent.domain.dto.HouseCriteriaDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 离线导购与画像共用的需求槽位提取。 */
public final class GuideRules {

    private static final Pattern RENT = Pattern.compile("(?<![0-9])([1-9][0-9]{2,5})(?:元)?(?:到|至|[-~—])([1-9][0-9]{2,5})(?![0-9])");
    private static final Pattern PRICE = Pattern.compile("(?<![0-9#-])([1-9][0-9]{2,5})(?![0-9-])");
    private static final Pattern ROOM = Pattern.compile("([一二两三四五12345])(?:室|居|房)");
    private static final Pattern CLOCK = Pattern.compile("([0-9]{1,2})(?:点|时|:|：)(半|[0-9]{1,2})?");
    private static final Pattern DATE = Pattern.compile("([0-9]{4}-[0-9]{2}-[0-9]{2})");
    private static final String[] ROOMS = {"one", "two", "two", "three", "four", "more"};
    private static final List<String> FEATURES = List.of("近地铁", "可做饭", "朝南", "阳台", "空调", "洗衣机",
            "有电梯", "养猫", "养狗", "民水民电", "采光", "安静", "精装修", "宽带", "冰箱");

    private GuideRules() {
    }

    /** 融合用户历次表达，后出现的同类条件优先。 */
    public static HouseCriteriaDTO criteria(List<String> messages) {
        HouseCriteriaDTO result = new HouseCriteriaDTO();
        for (String text : messages) {
            String normalized = text.replaceAll("\\s+", "");
            // 1. 提取预算区间或上下限，排除日期、电话与房源编号
            Matcher range = RENT.matcher(normalized);
            Matcher price = PRICE.matcher(normalized);
            if (range.find()) {
                result.setMinPrice(new BigDecimal(range.group(1)));
                result.setMaxPrice(new BigDecimal(range.group(2)));
            } else if (price.find()) {
                BigDecimal amount = new BigDecimal(price.group(1));
                boolean lower = normalized.substring(price.end()).startsWith("以上");
                result.setMinPrice(lower ? amount : null);
                result.setMaxPrice(lower ? null : amount);
            }
            // 2. 提取行政区、居室和出租类型，保留软性需求用于语义检索
            String address = normalized.replaceAll("我想|希望|帮我|看看|预算|找房|租房|想找|想在|附近|最好|推荐|找|在|租|的|想要|想|要", " ");
            Matcher city = Pattern.compile("(北京|上海|广州|深圳|杭州|成都|重庆|南京|武汉|西安|苏州|天津|[一-龥]{2,4}(?=市))市?").matcher(address);
            if (city.find()) {
                result.setCityName(city.group(1) + "市");
                address = address.replace(city.group(), " ");
            }
            Matcher region = Pattern.compile("([一-龥]{1,4}(?:区|县))").matcher(address);
            if (region.find() && !region.group().endsWith("小区")) {
                result.setRegionName(region.group());
            }
            Matcher room = ROOM.matcher(normalized);
            if (room.find()) {
                int index = "一二两三四五".indexOf(room.group(1));
                result.setRoomNum(index >= 0 ? ROOMS[index] : switch (room.group(1)) {
                    case "1" -> "one";
                    case "2" -> "two";
                    case "3" -> "three";
                    case "4" -> "four";
                    default -> "more";
                });
            }
            if (text.contains("整租") || text.contains("合租")) {
                result.setRentType(text.contains("整租") ? "whole" : "shared");
            }
        }
        result.setSemanticQuery(String.join(" ", messages));
        return result;
    }

    /** 返回可读的设施偏好标签。 */
    public static List<String> features(String text) {
        String normalized = text.replace("能做饭", "可做饭").replace("离地铁近", "近地铁");
        return FEATURES.stream().filter(normalized::contains).toList();
    }

    /** 支持明确日期或今天、明天、后天，时间不足时返回空让用户补充。 */
    public static String appointmentTime(String text) {
        Matcher date = DATE.matcher(text);
        Matcher clock = CLOCK.matcher(text);
        if (!clock.find()) {
            return null;
        }
        try {
            LocalDate day = date.find() ? LocalDate.parse(date.group()) : text.contains("后天")
                    ? LocalDate.now().plusDays(2) : text.contains("明天") ? LocalDate.now().plusDays(1)
                    : text.contains("今天") ? LocalDate.now() : null;
            int hour = Integer.parseInt(clock.group(1));
            if ((text.contains("下午") || text.contains("晚上")) && hour < 12) {
                hour += 12;
            }
            int minute = clock.group(2) == null ? 0 : "半".equals(clock.group(2)) ? 30 : Integer.parseInt(clock.group(2));
            return day == null ? null : day.atTime(LocalTime.of(hour, minute))
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (RuntimeException invalid) {
            return null;
        }
    }
}
