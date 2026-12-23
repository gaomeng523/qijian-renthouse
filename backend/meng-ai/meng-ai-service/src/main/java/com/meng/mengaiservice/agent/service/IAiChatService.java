package com.meng.mengaiservice.agent.service;

import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.ChatStreamDTO;
import com.meng.mengaiservice.agent.domain.dto.ReviewDTO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 对话和合同审查的 Servlet 流式入口。 */
public interface IAiChatService {

    /** 绑定本人身份或只读访客，按场景异步推送事件。 */
    SseEmitter chat(ChatStreamDTO req, TenantContext tenant, String ip);

    /** 登录后审查合同原文或本人租约。 */
    SseEmitter review(ReviewDTO req, TenantContext tenant, String ip);
}
