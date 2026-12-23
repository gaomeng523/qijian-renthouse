package com.meng.mengaiservice.agent.service;

import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.*;
import com.meng.mengaiservice.agent.domain.vo.*;

import java.util.List;
import java.util.Map;

/** 租客会话及上下文。 */
public interface IAiSessionService {

    /** 校验归属，创建会话并保存本轮问题与助手占位。 */
    MessageVO begin(ChatStreamDTO req, Long user, String traceId);

    /** 获取本人会话，越权和已删除均拒绝。 */
    SessionVO owned(Long id, Long user);

    /** 查询本人的未删除会话。 */
    List<SessionVO> list(Long user);

    /** 查询本人历史消息。 */
    List<MessageVO> messages(Long id, Long user);

    /** 查询最近十二条，按时间正序返回。 */
    List<MessageVO> recent(Long id, Long user);

    /** 持久化本轮回复及卡片，完成时刷新记忆。 */
    void save(MessageVO msg, Long user, boolean complete);

    /** 删除本人会话与缓存。 */
    void delete(Long id, Long user);

    /** 投递导购摘要并返回人工跳转信息。 */
    Map<String, Object> handoff(HandoffDTO req, TenantContext tenant);
}
