package com.meng.mengchatservice.chat.controller;

import com.meng.mengchatapi.domain.dto.ChatHandoffDTO;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengchatservice.chat.mapper.ChatSessionMapper;
import com.meng.mengchatservice.chat.service.IChatService;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 内部转接仅允许登录租客为本人投递摘要。 */
@ExtendWith(MockitoExtension.class)
class ChatHandoffControllerTest {

    @Mock
    private TokenService tokens;

    @Mock
    private ChatSessionMapper sessions;

    @Mock
    private IChatService chat;

    @InjectMocks
    private ChatHandoffController controller;

    @Test
    void blocksOtherTenantAndSystemAccount() {
        LoginUserDTO login = new LoginUserDTO();
        login.setUserId(1L);
        login.setUserFrom("app");
        when(tokens.getLoginUser()).thenReturn(login);
        ChatHandoffDTO request = new ChatHandoffDTO();
        request.setUserId(2L);
        assertThatThrownBy(() -> controller.handoff(null, request)).isInstanceOf(ServiceException.class);
        login.setUserFrom("sys");
        request.setUserId(1L);
        assertThatThrownBy(() -> controller.handoff(null, request)).isInstanceOf(ServiceException.class);
        verifyNoInteractions(chat);
    }

    @Test
    void sendsOneTenantSummary() {
        LoginUserDTO login = new LoginUserDTO();
        login.setUserId(1L);
        login.setUserFrom("app");
        when(tokens.getLoginUser()).thenReturn(login);
        when(sessions.findReception(null)).thenReturn(2L);
        ChatSessionVO session = new ChatSessionVO();
        session.setId(33L);
        when(chat.createOrGetSession(any())).thenReturn(session);
        ChatHandoffDTO request = new ChatHandoffDTO();
        request.setUserId(1L);
        request.setSummary("意向南山区两居");
        assertThat(controller.handoff(null, request).getData().getId()).isEqualTo(33L);
        verify(chat).sendMessageAndPush(argThat(msg -> msg.getContent().equals("【AI 导购摘要】意向南山区两居")
                && msg.getReceiverId().equals(2L) && msg.getSessionId().equals(33L)),
                argThat(sender -> sender.isTenant() && sender.id().equals(1L)));
    }
}
