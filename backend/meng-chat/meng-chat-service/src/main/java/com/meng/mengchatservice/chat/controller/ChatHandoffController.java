package com.meng.mengchatservice.chat.controller;

import com.meng.mengchatapi.domain.dto.*;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatapi.feign.ChatHandoffFeignClient;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.mapper.ChatSessionMapper;
import com.meng.mengchatservice.chat.service.IChatService;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

/** 租客授权转接人工会话。 */
@RestController
public class ChatHandoffController implements ChatHandoffFeignClient {

    @Resource
    private TokenService tokenService;

    @Resource
    private ChatSessionMapper sessionMapper;

    @Resource
    private IChatService chatService;

    /** 用本人身份创建咨询会话并复用原消息推送事务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<ChatSessionVO> handoff(String authorization, ChatHandoffDTO req) {
        // 1. 校验租客来源与接待账号
        var login = tokenService.getLoginUser();
        ChatUser tenant = ChatUser.of(login);
        if (!tenant.isTenant() || !tenant.id().equals(req.getUserId())) {
            throw new ServiceException(ResultCode.ACCESS_DENIED);
        }
        Long target = sessionMapper.findReception(req.getTargetId());
        if (target == null) {
            throw new ServiceException("暂无可用接待账号", ResultCode.DATA_NOT_FOUND.getCode());
        }
        // 2. 复用现有房源咨询与消息机制
        ChatSessionCreateReqDTO create = new ChatSessionCreateReqDTO();
        create.setUserId(tenant.id());
        create.setUserName(login.getUserName());
        create.setTargetId(target);
        create.setHouseId(req.getHouseId());
        ChatSessionVO session = chatService.createOrGetSession(create);
        ChatSendMsgReqDTO message = new ChatSendMsgReqDTO();
        message.setSessionId(session.getId());
        message.setSenderId(tenant.id());
        message.setSenderName(login.getUserName());
        message.setReceiverId(target);
        message.setContent("【AI 导购摘要】" + req.getSummary());
        chatService.sendMessageAndPush(message, tenant);
        return R.ok(session);
    }
}
