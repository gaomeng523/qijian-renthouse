package com.meng.mengaiservice.agent.controller;

import com.meng.mengaiservice.agent.confirm.ActionConfirmManager;
import com.meng.mengaiservice.agent.domain.TenantContext;
import com.meng.mengaiservice.agent.domain.dto.*;
import com.meng.mengaiservice.agent.domain.vo.*;
import com.meng.mengaiservice.agent.service.IAiChatService;
import com.meng.mengaiservice.agent.service.IAiSessionService;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 承接租客导购与合同审查的 SSE 请求，从当前 HTTP 请求提取身份并交给业务层。
 * 访客可发起只读咨询，个人会话操作需核验登录身份。预约写入单独暴露确认入口，模型生成草稿不触发提交。
 */
@RestController
public class AiChatController {

    @Resource
    private TokenService tokenService;

    @Resource
    private IAiChatService chatService;

    @Resource
    private IAiSessionService sessions;

    @Resource
    private ActionConfirmManager confirmations;

    /** 访客只读找房与租务咨询，登录租客可续聊。 */
    @PostMapping(value = "/nologin/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestBody @Validated ChatStreamDTO req, HttpServletRequest request,
                           HttpServletResponse response) {
        headers(response);
        return chatService.chat(req, identity(request), request.getRemoteAddr());
    }

    /** 合同文本与本人租约审查流。 */
    @PostMapping(value = "/contract/review/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter review(@RequestBody @Validated ReviewDTO req, HttpServletRequest request,
                             HttpServletResponse response) {
        headers(response);
        return chatService.review(req, identity(request), request.getRemoteAddr());
    }

    /** 查询本人全部有效会话。 */
    @GetMapping("/session/list")
    public R<List<SessionVO>> list(HttpServletRequest request) {
        return R.ok(sessions.list(identity(request).requireUser()));
    }

    /** 查询本人会话历史与已下发卡片快照。 */
    @GetMapping("/session/{sessionId}/messages")
    public R<List<MessageVO>> messages(@PathVariable("sessionId") Long id, HttpServletRequest request) {
        return R.ok(sessions.messages(id, identity(request).requireUser()));
    }

    /** 逻辑删除本人会话。 */
    @DeleteMapping("/session/{sessionId}")
    public R<Boolean> delete(@PathVariable("sessionId") Long id, HttpServletRequest request) {
        sessions.delete(id, identity(request).requireUser());
        return R.ok(true);
    }

    /** 租客点击确认后唯一允许提交 AI 预约的入口。 */
    @PostMapping("/agent/confirm-action")
    public R<Map<String, Object>> confirm(@RequestBody @Validated ConfirmActionDTO req, HttpServletRequest request) {
        return R.ok(confirmations.confirm(req, identity(request)));
    }

    /** 投递导购摘要并返回人工会话编号。 */
    @PostMapping("/chat/handoff")
    public R<Map<String, Object>> handoff(@RequestBody @Validated HandoffDTO req, HttpServletRequest request) {
        return R.ok(sessions.handoff(req, identity(request)));
    }

    private TenantContext identity(HttpServletRequest request) {
        // 在 Servlet 请求线程解析登录用户，同时保留下游服务鉴权所需的请求头，避免异步线程再查请求上下文。
        return new TenantContext(tokenService.getLoginUser(request), request.getHeader(HttpHeaders.AUTHORIZATION));
    }

    private void headers(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        // 提示支持该响应头的反向代理关闭缓冲，避免多个增量事件积攒到一起才显示。
        response.setHeader("X-Accel-Buffering", "no");
    }
}
