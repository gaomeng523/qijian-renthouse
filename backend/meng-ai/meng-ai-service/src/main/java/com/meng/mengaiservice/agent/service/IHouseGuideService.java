package com.meng.mengaiservice.agent.service;

import com.meng.mengaiservice.agent.domain.dto.HouseCriteriaDTO;
import com.meng.mengaiservice.agent.domain.vo.HouseCardVO;
import com.meng.mengaiservice.monitor.service.InvocationTrace;

import java.util.List;

/** 服务端找房与对比。 */
public interface IHouseGuideService {

    /** 按硬条件筛选并结合语义偏好推荐。 */
    List<HouseCardVO> search(HouseCriteriaDTO criteria, InvocationTrace trace);

    /** 按输入顺序核验实时上架房源并计算设备差异。 */
    List<HouseCardVO> details(List<Long> ids);
}
