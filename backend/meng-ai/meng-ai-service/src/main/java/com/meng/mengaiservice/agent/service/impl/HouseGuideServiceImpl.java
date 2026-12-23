package com.meng.mengaiservice.agent.service.impl;

import com.meng.mengaiservice.agent.domain.dto.HouseCriteriaDTO;
import com.meng.mengaiservice.agent.domain.vo.HouseCardVO;
import com.meng.mengaiservice.agent.service.IHouseGuideService;
import com.meng.mengaiservice.config.*;
import com.meng.mengaiservice.monitor.service.InvocationTrace;
import com.meng.mengaiservice.rag.rerank.DashScopeRerankClient;
import com.meng.mengaiservice.sync.service.HouseTextBuilder;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.menghouseapi.constants.HouseConstants;
import com.meng.menghouseapi.domain.dto.HouseSearchReqDTO;
import com.meng.menghouseapi.domain.vo.*;
import com.meng.menghouseapi.feign.HouseFeignClient;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 语义召回与数据库筛选共用实时可见性校验。 */
@Service
public class HouseGuideServiceImpl implements IHouseGuideService {

    @Resource
    private QdrantStore store;

    @Resource
    private AiProperties properties;

    @Resource
    private DashScopeModels models;

    @Resource
    private DashScopeRerankClient rerank;

    @Resource
    private HouseFeignClient houses;

    /** 先召回再以实时房态和价格过滤，最多推荐四套。 */
    @Override
    public List<HouseCardVO> search(HouseCriteriaDTO criteria, InvocationTrace trace) {
        // 1. 尝试向量召回，查询结果不能直接用作卡片
        String query = StringUtils.defaultIfBlank(criteria.getSemanticQuery(), "找房");
        List<HouseDetailVO> rows = List.of();
        if (properties.getDashscope().configured() && store.online()) {
            try {
                rows = filter(load(store.houses(criteria, models.embed(query, trace::addEmbedding))), criteria);
            } catch (RuntimeException unavailable) {
                trace.fallback("房源向量服务不可用");
            }
        }
        // 2. 无有效候选时使用房源服务多条件查询
        if (rows.isEmpty()) {
            trace.fallback("使用房源数据库筛选");
            HouseSearchReqDTO request = new HouseSearchReqDTO();
            BeanUtils.copyProperties(criteria, request);
            request.setPageSize(50);
            List<Long> ids = data(houses.searchList(request)).getList().stream()
                    .map(HouseListItemVO::getId).limit(50).toList();
            rows = filter(load(ids), criteria);
            rows.sort(Comparator.comparingInt((HouseDetailVO row) -> relevance(row, query)).reversed());
        }
        // 3. 对核实后的最新房源文本重排，失败保留原顺序
        List<HouseDetailVO> candidates = rows.stream().limit(12).toList();
        var scores = rerank.scores(query, candidates.stream().map(HouseTextBuilder::build).toList(), trace::addRerank);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            order.add(i);
        }
        if (scores.isEmpty() && !candidates.isEmpty()) {
            trace.fallback("房源使用原始召回顺序");
        }
        if (!scores.isEmpty()) {
            order.sort(Comparator.comparingDouble((Integer i) -> scores.get(i)).reversed());
        }
        return order.stream().limit(4).map(i -> card(candidates.get(i))).toList();
    }

    /** 实时单查或对比，任一指定房源失效则提示重新选择。 */
    @Override
    public List<HouseCardVO> details(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > 3 || new HashSet<>(ids).size() != ids.size()
                || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ServiceException(ResultCode.INVALID_PARA);
        }
        List<HouseCardVO> cards = load(ids).stream().map(this::card).toList();
        if (cards.size() != ids.size()) {
            throw new ServiceException(ResultCode.HOUSE_STATUS_ERROR);
        }
        Set<String> shared = new HashSet<>(cards.get(0).getDevices());
        cards.forEach(item -> shared.retainAll(item.getDevices()));
        cards.forEach(item -> item.setDifferentDevices(item.getDevices().stream()
                .filter(device -> !shared.contains(device)).toList()));
        return cards;
    }

    private int relevance(HouseDetailVO row, String query) {
        String text = HouseTextBuilder.build(row);
        int score = 0;
        for (int i = 1; i < query.length(); i++) {
            if (text.contains(query.substring(i - 1, i + 1))) {
                score++;
            }
        }
        return score;
    }

    private List<HouseDetailVO> filter(List<HouseDetailVO> rows, HouseCriteriaDTO c) {
        return rows.stream().filter(h -> h.getPrice() != null
                && (StringUtils.isBlank(c.getCityName()) || StringUtils.contains(h.getCityName(), c.getCityName()))
                && (StringUtils.isBlank(c.getRegionName()) || StringUtils.contains(h.getRegionName(), c.getRegionName()))
                && (StringUtils.isBlank(c.getRoomNum()) || c.getRoomNum().equals(h.getRoomNum()))
                && (StringUtils.isBlank(c.getRentType()) || c.getRentType().equals(h.getRentType()))
                && (c.getMinPrice() == null || h.getPrice().compareTo(c.getMinPrice()) >= 0)
                && (c.getMaxPrice() == null || h.getPrice().compareTo(c.getMaxPrice()) <= 0))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private List<HouseDetailVO> load(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        var rows = data(houses.upDetails(ids)).stream().filter(h -> HouseConstants.STATUS_UP.equals(h.getStatus()))
                .collect(Collectors.toMap(HouseDetailVO::getId, Function.identity()));
        return ids.stream().distinct().map(rows::get).filter(Objects::nonNull).toList();
    }

    private HouseCardVO card(HouseDetailVO row) {
        HouseCardVO card = new HouseCardVO();
        BeanUtils.copyProperties(row, card);
        card.setRentTypeText(row.getRentTypeName());
        card.setRoomNumText(row.getRoomNumName());
        card.setPositionText(row.getPositionName());
        card.setTags(row.getTagNames() == null ? List.of() : row.getTagNames());
        card.setDevices(row.getDeviceNames() == null ? List.of() : row.getDeviceNames());
        card.setDifferentDevices(List.of());
        if (row.getPrice() != null && row.getArea() != null && row.getArea().signum() > 0) {
            card.setUnitPrice(row.getPrice().divide(row.getArea(), 2, RoundingMode.HALF_UP));
        }
        return card;
    }

    private <T> T data(R<T> response) {
        if (response == null || response.getCode() != ResultCode.SUCCESS.getCode() || response.getData() == null) {
            throw new ServiceException("房源查询暂不可用");
        }
        return response.getData();
    }
}
