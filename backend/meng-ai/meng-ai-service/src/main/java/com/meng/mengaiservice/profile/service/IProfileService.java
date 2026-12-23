package com.meng.mengaiservice.profile.service;

import com.meng.mengaiservice.profile.domain.dto.ProfileTaskDTO;
import com.meng.mengaiservice.profile.domain.vo.TenantProfileVO;

/** 画像异步提取与管理员查询。 */
public interface IProfileService {

    /** 异步发送提取任务，队列不可用时本地执行。 */
    void schedule(Long userId, Long sessionId);

    /** 从本人导购会话增量提取偏好。 */
    void extract(ProfileTaskDTO task);

    /** 返回租客画像或空。 */
    TenantProfileVO find(Long userId);
}
