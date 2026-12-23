package com.meng.mengaiservice.agent.service;

import com.meng.mengaiservice.agent.domain.ChatTurn;
import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.ReviewDTO;
import com.meng.mengaiservice.rag.domain.vo.RetrievalHitVO;
import com.meng.mengaiservice.rag.service.IHybridRetrievalService;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengorderapi.domain.vo.LeaseSummaryVO;
import com.meng.mengorderapi.feign.OrderAgentFeignClient;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 为租务问答和合同审查准备材料。租约从本人订单中筛选，平台知识按切片编号引用，
 * 让前端展示的出处与模型读到的证据一致。离线审查只提示预设措辞命中的核对项，不能据此认定合同安全。
 */
@Component
public class ContractAssistant {

    @Resource
    private IHybridRetrievalService retrieval;

    @Resource
    private OrderAgentFeignClient orders;

    /** 只允许从当前租客的有效或待支付租约中选择。 */
    public String source(ReviewDTO review, TenantContext tenant) {
        // 1. 入口已校验两种来源互斥，粘贴文本无需查询个人订单。
        if (StringUtils.isNotBlank(review.getContractText())) {
            return review.getContractText();
        }
        // 2. 先限定本人可见范围，再应用订单号条件，避免仅凭请求中的订单号读取租约。
        var response = orders.leases(tenant.getAuthorization(), tenant.requireUser());
        if (response == null || response.getCode() != ResultCode.SUCCESS.getCode() || response.getData() == null) {
            throw new ServiceException("查询租约失败");
        }
        LeaseSummaryVO lease = response.getData().stream()
                .filter(row -> Set.of("ACTIVE", "PENDING_PAY").contains(row.getStatus()))
                .filter(row -> review.getOrderId() == null || review.getOrderId().equals(row.getId()))
                // Boolean 自然顺序为 false 在前，ACTIVE 的比较键为 false，因此未指定订单时优先选有效租约。
                .min(Comparator.comparing(row -> !"ACTIVE".equals(row.getStatus())))
                .orElseThrow(() -> new ServiceException("未找到本人可解读的租约", ResultCode.DATA_NOT_FOUND.getCode()));
        return "房源：" + lease.getHouseTitle() + "，月租" + lease.getMonthlyRent() + "元，押金" + lease.getDeposit()
                + "元，租期" + lease.getLeaseMonths() + "个月，" + lease.getStartDate() + "至" + lease.getEndDate()
                + "，补充条款：" + StringUtils.defaultString(lease.getContractRemark());
    }

    /** 组装编号引用并返回与前端编号一致的模型上下文。 */
    public String references(ChatTurn turn, String question, boolean review) {
        // 1. 合同检查分别检索押金、解约、维修与收费
        turn.send("tool_status", Map.of("step", "retrieve", "label", "正在检索租务规则"));
        // 多项检查可能命中同一切片。LinkedHashMap 按主键去重，重复放入不会改变首次命中的顺序。
        Map<Long, RetrievalHitVO> hits = new LinkedHashMap<>();
        List<String> queries = review ? List.of("押金退还", "提前退租违约金", "自然损坏维修责任", "水电物业费计费")
                : List.of(StringUtils.left(question, 512));
        for (String query : queries) {
            // 审查按主题各取一条，防止某个主题占满全部引用。普通提问则集中取同一问题的前四条。
            var result = retrieval.retrieve(query, review ? 1 : 4);
            turn.getTrace().addEmbedding(result.getEmbeddingTokens());
            turn.getTrace().addRerank(result.getRerankTokens());
            if (!result.isDenseAvailable() || !result.isReranked()) {
                turn.getTrace().fallback("知识检索使用关键词或融合排序");
            }
            result.getHits().forEach(hit -> hits.put(hit.getChunkId(), hit));
        }
        // 2. 编号、出处、原文同时用于引用卡和模型回答
        List<Map<String, Object>> citations = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (RetrievalHitVO hit : hits.values()) {
            int index = citations.size() + 1;
            Map<String, Object> citation = new LinkedHashMap<>();
            citation.put("index", index);
            citation.put("docId", hit.getDocId());
            citation.put("chunkId", hit.getChunkId());
            citation.put("docTitle", hit.getDocTitle());
            citation.put("sectionPath", hit.getSectionPath());
            citation.put("snippet", hit.getContent());
            citation.put("rerankScore", hit.getRerankScore());
            citations.add(citation);
            text.append("[").append(index).append("] ").append(hit.getSectionPath()).append("\n")
                    .append(hit.getContent()).append("\n");
        }
        turn.getTrace().getRow().setRagHitCount(citations.size());
        turn.card("citations", citations);
        return text.toString();
    }

    /** 离线模式仅标记文本中出现的风险信号，并列出核对依据。 */
    public String review(String text, String references) {
        List<String> red = new ArrayList<>();
        List<String> yellow = new ArrayList<>();
        List<String> green = new ArrayList<>();
        if (StringUtils.containsAny(text, "不退押金", "押金不退", "没收押金", "概不退", "无条件扣除")) {
            red.add("发现押金一律不退或直接没收的表述，请要求逐项列明扣款依据与退款期限。");
        }
        if (StringUtils.containsAny(text, "随时进入", "随意入户", "概不负责", "全部由租客", "全部由乙方", "单方涨租")) {
            red.add("存在单方权利或免责表述，请书面明确入户条件、维修责任和调价边界。");
        }
        if (StringUtils.containsAny(text, "违约金", "提前退", "提前解约")) {
            yellow.add("核对提前解约通知期、违约金基数，避免与押金重复扣减。");
        }
        if (StringUtils.containsAny(text, "水电", "物业", "服务费", "维修")) {
            yellow.add("确认费用单价、分摊凭证及自然损耗维修承担方。");
        }
        if (StringUtils.containsAny(text, "按表计费", "凭票", "逐项列明", "双方协商", "自然损耗由出租")) {
            green.add("有明确计费、协商或损耗分工的文字，可保留并核对执行细节。");
        }
        String detail = text.startsWith("房源：") && text.contains("，补充条款：")
                ? text.substring(0, text.indexOf("，补充条款：")) + "\n" : "";
        return detail + "高风险（红）：" + (red.isEmpty() ? "未识别到预设高风险表述。" : String.join("", red))
                + "\n需留心（黄）：" + (yellow.isEmpty() ? "核实退租、押金及费用明细是否完整。" : String.join("", yellow))
                + "\n常规合理（绿）：" + (green.isEmpty() ? "材料不足，暂不判定条款合理性。" : String.join("", green))
                + "\n仅供签约核对，具体争议请咨询专业人士。\n"
                + (references.isEmpty() ? "暂无平台条款可引用。" : "核对依据：\n" + references);
    }
}
