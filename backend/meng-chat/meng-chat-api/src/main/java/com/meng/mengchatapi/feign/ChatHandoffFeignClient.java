package com.meng.mengchatapi.feign;

import com.meng.mengchatapi.domain.dto.ChatHandoffDTO;
import com.meng.mengchatapi.domain.vo.ChatSessionVO;
import com.meng.mengcommondomain.domain.R;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

/** AI 内部转人工契约。 */
@FeignClient(contextId = "chatHandoffFeignClient", value = "meng-chat")
public interface ChatHandoffFeignClient {

    /** 透传登录租客令牌，创建或复用会话并投递一条摘要。 */
    @PostMapping("/internal/ai/handoff")
    R<ChatSessionVO> handoff(@RequestHeader("Authorization") String authorization,
                             @RequestBody @Valid ChatHandoffDTO req);
}
