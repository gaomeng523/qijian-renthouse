package com.meng.mengaiservice.agent.tools;

import com.meng.mengadminapi.appuser.feign.AppUserFeignClient;
import com.meng.mengaiservice.agent.confirm.ActionConfirmManager;
import com.meng.mengaiservice.agent.domain.ChatTurn;
import com.meng.mengaiservice.agent.domain.dto.*;
import com.meng.mengaiservice.agent.domain.vo.HouseCardVO;
import com.meng.mengaiservice.agent.service.IHouseGuideService;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderapi.domain.dto.AppointmentWindowDTO;
import com.meng.mengorderapi.domain.vo.AppointmentConflictVO;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/**
 * 每轮单独创建的 Spring AI 工具集。{@code @Tool} 描述能力，方法参数定义模型可填写的输入，
 * 工具返回值供模型继续推理，卡片则通过本轮 SSE 直接发送给租客。
 * <p>模型参数可能受用户文本影响，严禁让模型传入 userId。身份始终取自服务端绑定的租客上下文，
 * 预约工具只生成待确认卡，手机号和令牌不随工具返回值交给模型。
 */
@RequiredArgsConstructor
public class HouseGuideTools {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ChatTurn turn;
    private final IHouseGuideService guide;
    private final OrderAgentFeignClient orders;
    private final AppUserFeignClient users;
    private final ActionConfirmManager confirmations;

    /** 明确要求生成草稿时，由草稿工具一次完成档期校验，避免模型只查档期就用文字模拟确认卡。 */
    public List<ToolCallback> callbacks(String question) {
        boolean draft = StringUtils.containsAny(question, "帮我约", "替我约", "我要预约", "请预约")
                && !StringUtils.containsAny(question, "能否", "可以吗", "能不能", "只查", "先查", "不要约");
        return Arrays.stream(ToolCallbacks.from(this))
                .filter(tool -> !draft || !"checkAppointmentSlots".equals(tool.getToolDefinition().name()))
                .toList();
    }

    /** 从真实上架房源中推荐并下发卡片。 */
    @Tool(description = "查询真实房源。criteria 包含 cityName、regionName、minPrice、maxPrice、roomNum(one/two/three/four/more)、rentType(whole/shared)、semanticQuery。未指定字段留空。")
    public List<HouseCardVO> searchHouses(HouseCriteriaDTO criteria) {
        return run("searchHouses", "正在筛选上架房源", () -> {
            // 检索候选需经导购服务回源核对上架状态和价格，用同一批真实结果生成卡片与工具响应。
            var cards = guide.search(criteria, turn.getTrace());
            turn.card("house_cards", cards);
            return cards;
        });
    }

    /** 指定两至三套房源对比，保持原顺序。 */
    @Tool(description = "对比用户已选的两至三套房源，按上次卡片中的真实编号传入。")
    public List<HouseCardVO> compareHouses(List<Long> houseIds) {
        return run("compareHouses", "正在核实房源差异", () -> {
            if (houseIds == null || houseIds.size() < 2 || houseIds.size() > 3) {
                throw new ServiceException(ResultCode.INVALID_PARA);
            }
            var cards = guide.details(houseIds);
            turn.card("comparison_card", cards);
            return cards;
        });
    }

    /** 仅查本人时间冲突及房源占用概况。 */
    @Tool(description = "仅查询未来七天档期时使用。明确要求预约且房源时间已知时直接调用 proposeAppointment，它会检查档期。appointTime 可空，格式 yyyy-MM-dd HH:mm:ss。")
    // @ToolParam(required = false) 允许省略具体时刻，此时查询窗口概况。
    public Object checkAppointmentSlots(Long houseId, @ToolParam(required = false) String appointTime) {
        if (turn.getTenant().getUserId() == 0) {
            return "请先登录租客账号查看档期";
        }
        return run("checkAppointmentSlots", "正在核对预约档期", () ->
                slots(houseId, StringUtils.isBlank(appointTime) ? null : parse(appointTime)));
    }

    /** 生成草稿且只向本人推送确认卡，绝不在工具中创建预约。 */
    @Tool(description = "用户明确要求约看且房源、未来七天具体时间都已确定时，本轮直接调用。自动核验档期并生成待确认卡，无需提前询问确认。时间 yyyy-MM-dd HH:mm:ss。不能代用户提交。")
    public String proposeAppointment(Long houseId, String appointTime, @ToolParam(required = false) String remark) {
        if (turn.getTenant().getUserId() == 0) {
            return "请先登录租客账号预约看房";
        }
        return run("proposeAppointment", "正在生成待确认预约", () -> {
            // 1. 禁止一轮多张确认卡，校验房态与时间
            if (turn.getCards().containsKey("action_confirm")) {
                return "已有待确认卡，请核对后点击确认";
            }
            LocalDateTime time = parse(appointTime);
            // 旧卡片展示后可能调价或下架。草稿只接受房源编号，重新查询上架详情，避免沿用模型记忆中的房态。
            HouseCardVO house = guide.details(List.of(houseId)).get(0);
            var conflict = slots(houseId, time);
            if (conflict.isUserConflict() || conflict.isHouseConflict()) {
                return "该时段已有预约，请选择其他时间";
            }
            // 2. 仅用服务端登录身份查询联系资料
            var tenant = turn.getTenant();
            AppointmentDraftDTO draft = new AppointmentDraftDTO();
            draft.setUserId(tenant.requireUser());
            draft.setSessionId(turn.getMessage().getSessionId());
            draft.setMessageId(turn.getMessage().getId());
            draft.setHouseId(houseId);
            draft.setHouseTitle(house.getTitle());
            draft.setAppointTime(time);
            draft.setUserName(StringUtils.defaultString(tenant.getName()));
            draft.setUserPhone("");
            draft.setRemark(StringUtils.left(StringUtils.defaultString(remark), 255));
            try {
                var response = users.findById(tenant.requireUser());
                if (response != null && response.getCode() == ResultCode.SUCCESS.getCode() && response.getData() != null
                        && tenant.getUserId().equals(response.getData().getUserId())) {
                    draft.setUserPhone(StringUtils.defaultString(response.getData().getPhoneNumber()));
                    draft.setUserName(StringUtils.defaultIfBlank(response.getData().getNickName(), draft.getUserName()));
                }
            } catch (RuntimeException unavailable) {
                draft.setUserPhone("");
            }
            // 3. 生成一次性确认凭据，模型只能看到提示文本
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("actionType", "CREATE_APPOINTMENT");
            card.put("status", "WAIT_CONFIRM");
            card.put("houseId", houseId);
            card.put("houseTitle", house.getTitle());
            card.put("appointTime", TIME.format(time));
            card.put("userName", draft.getUserName());
            card.put("userPhone", draft.getUserPhone());
            card.put("remark", draft.getRemark());
            card.put("confirmToken", confirmations.issue(draft));
            card.put("expiresInSeconds", ActionConfirmManager.TTL_SECONDS);
            card.put("expiresAt", System.currentTimeMillis() + ActionConfirmManager.TTL_SECONDS * 1000L);
            turn.card("action_confirm", card);
            return "已生成待确认预约，请在十分钟内核对并点击确认。当前尚未提交。";
        });
    }

    private LocalDateTime parse(String value) {
        try {
            LocalDateTime time = LocalDateTime.parse(value.replace(' ', 'T')).withNano(0);
            LocalDateTime now = LocalDateTime.now();
            if (time.isAfter(now) && time.isBefore(now.plusDays(7))) {
                return time;
            }
        } catch (RuntimeException invalid) {
            // 统一返回业务提示
        }
        throw new ServiceException("请选择未来七天内的有效时间", ResultCode.INVALID_PARA.getCode());
    }

    private AppointmentConflictVO slots(Long houseId, LocalDateTime time) {
        AppointmentWindowDTO req = new AppointmentWindowDTO();
        req.setHouseId(houseId);
        // 只接收模型给出的房源与时间。查询谁的冲突记录由本轮登录身份决定。
        req.setUserId(turn.getTenant().requireUser());
        req.setStartTime(time);
        var result = orders.availability(turn.getTenant().getAuthorization(), req);
        if (result == null || result.getCode() != ResultCode.SUCCESS.getCode() || result.getData() == null) {
            throw new ServiceException("无法核实预约档期");
        }
        return result.getData();
    }

    private <T> T run(String name, String label, Supplier<T> task) {
        turn.send("tool_status", Map.of("step", name, "label", label));
        return turn.getTrace().tool(name, task);
    }
}
