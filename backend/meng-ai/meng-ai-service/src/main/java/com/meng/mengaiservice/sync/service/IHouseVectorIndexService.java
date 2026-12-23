package com.meng.mengaiservice.sync.service;

import com.meng.mengaiservice.sync.domain.vo.HouseIndexStatusVO;

/** 房源向量维护。 */
public interface IHouseVectorIndexService {

    /** 全量对齐上架房源，返回写入数量。 */
    int rebuild();

    /** 按最新房态幂等更新或移除指定房源。 */
    void sync(Long houseId);

    /** 查看房源及向量库规模和最近同步时间。 */
    HouseIndexStatusVO status();
}
