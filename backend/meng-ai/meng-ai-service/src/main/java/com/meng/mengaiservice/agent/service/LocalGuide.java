package com.meng.mengaiservice.agent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengaiservice.agent.domain.ChatTurn;
import com.meng.mengaiservice.agent.domain.dto.ChatStreamDTO;
import com.meng.mengaiservice.agent.domain.vo.*;
import com.meng.mengaiservice.agent.tools.HouseGuideTools;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 本地意图处理器，和模型使用同一组工具和数据源。 */
@Component
public class LocalGuide {

    private static final Pattern ID = Pattern.compile("(?:#|房源编号|房源)([0-9]{1,10})(?![0-9])|(?<![0-9])([0-9]{7,10})(?![0-9])");
    private static final Pattern INDEX = Pattern.compile("第([一二三四1234])");

    @Resource
    private ObjectMapper json;

    /** 从最近卡片恢复指代，禁止把卡片中的确认凭据带入模型。 */
    public List<Long> priorIds(List<MessageVO> history) {
        for (int i = history.size() - 1; i >= 0; i--) {
            String raw = history.get(i).getCardsJson();
            if (raw == null) {
                continue;
            }
            try {
                var cards = json.readTree(raw);
                for (String key : List.of("comparison_card", "house_cards")) {
                    if (cards.has(key)) {
                        List<Long> ids = new ArrayList<>();
                        cards.get(key).forEach(row -> ids.add(row.path("id").asLong()));
                        return ids;
                    }
                }
            } catch (Exception invalid) {
                continue;
            }
        }
        return List.of();
    }

    /** 仅房源查找、对比与档期预检，写操作必须再次由本人确认。 */
    public String answer(ChatStreamDTO req, List<MessageVO> history, ChatTurn turn,
                         HouseGuideTools tools, IHouseGuideService guide) {
        // 1. 解析明确编号和“第一套”等指代
        String text = req.getMessage();
        List<Long> prior = priorIds(history);
        List<Long> chosen = new ArrayList<>();
        Matcher ids = ID.matcher(text);
        while (ids.find()) {
            chosen.add(Long.parseLong(ids.group(1) == null ? ids.group(2) : ids.group(1)));
        }
        Matcher index = INDEX.matcher(text);
        while (index.find()) {
            int pos = "一二三四1234".indexOf(index.group(1)) % 4;
            if (pos >= prior.size()) {
                return "请先选择一套已展示的房源，或提供房源编号。";
            }
            chosen.add(prior.get(pos));
        }
        if (StringUtils.containsAny(text, "对比", "比较", "哪套")) {
            int count = text.contains("三套") ? 3 : 2;
            List<Long> selected = chosen.isEmpty() ? prior.stream().limit(count).toList() : chosen;
            if (selected.size() < 2 || selected.size() > 3) {
                return "请指定两到三套房源，或先搜索后说“对比前两套”。";
            }
            return describe(tools.compareHouses(selected), true);
        }
        // 2. 未明确预约对象或时间时只追问，不产生确认凭据
        Long house = chosen.isEmpty() ? req.getContextHouseId() : chosen.get(0);
        if (house == null && prior.size() == 1) {
            house = prior.get(0);
        }
        String previous = history.stream().filter(row -> "USER".equals(row.getRole())).map(MessageVO::getContent)
                .reduce((first, last) -> last).orElse("");
        boolean followUp = GuideRules.appointmentTime(text) != null
                && StringUtils.containsAny(previous, "预约", "约看", "帮我约", "看房");
        if (followUp && chosen.isEmpty()) {
            Matcher lastIndex = INDEX.matcher(previous);
            if (lastIndex.find()) {
                int pos = "一二三四1234".indexOf(lastIndex.group(1)) % 4;
                if (pos < prior.size()) {
                    house = prior.get(pos);
                }
            }
        }
        if (followUp || StringUtils.containsAny(text, "预约", "约看", "帮我约", "看房", "档期", "时段")
                || (GuideRules.appointmentTime(text) != null && text.contains("约"))) {
            if (turn.getTenant().getUserId() == 0) {
                return "请先登录租客账号，再查询档期或预约看房。";
            }
            if (house == null || chosen.size() > 1) {
                return "请指定要预约的房源编号或第几套。";
            }
            String time = GuideRules.appointmentTime(text);
            if (StringUtils.containsAny(text, "档期", "有空", "时段", "能约吗")) {
                var slots = (AppointmentConflictVO) tools.checkAppointmentSlots(house, time);
                return "未来七天房源已约时间：" + slots.getHouseTimes() + "，本人已有预约：" + slots.getUserTimes()
                        + (time == null ? "" : slots.isUserConflict() || slots.isHouseConflict() ? "。目标时间冲突。" : "。目标时间可约。");
            }
            return time == null ? "请补充未来七天的具体日期和时间，例如明天下午3点。"
                    : tools.proposeAppointment(house, time, "");
        }
        // 3. 详情追问回查实时数据，其余请求合并历史偏好
        if (house != null && (!chosen.isEmpty() || req.getContextHouseId() != null)
                && !StringUtils.containsAny(text, "换一批", "其他", "重新找")) {
            var cards = guide.details(List.of(house));
            turn.card("house_cards", cards);
            return describe(cards, false);
        }
        List<String> demands = history.stream().filter(m -> "USER".equals(m.getRole())).map(MessageVO::getContent)
                .collect(Collectors.toCollection(ArrayList::new));
        demands.add(text);
        var criteria = GuideRules.criteria(demands);
        var cards = tools.searchHouses(criteria);
        if (cards.isEmpty()) {
            return "暂无符合条件的上架房源。可以放宽约 10% 的预算或调整意向区域后再试。";
        }
        return describe(cards, false);
    }

    private String describe(List<HouseCardVO> cards, boolean compare) {
        return (compare ? "按实时月租与面积对比：\n" : "为您查到这些上架房源：\n") + cards.stream()
                .map(card -> card.getTitle() + "（#" + card.getId() + "），月租" + card.getPrice() + "元"
                        + (card.getUnitPrice() == null ? "" : "，约" + card.getUnitPrice() + "元/㎡/月")
                        + "，" + String.join("、", compare ? card.getDifferentDevices() : card.getTags()))
                .collect(Collectors.joining("\n"));
    }
}
