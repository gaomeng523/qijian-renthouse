package com.meng.mengaiservice.agent.domain;

import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import lombok.Getter;

/** 仅在 Servlet 请求线程由登录结果构造，禁止将本对象传入模型或日志。 */
@Getter
public final class TenantContext {

    private final Long userId;
    private final String name;
    private final String authorization;

    /** 无有效租客令牌时使用只读访客身份。 */
    public TenantContext(LoginUserDTO login, String header) {
        boolean valid = login != null && "app".equals(login.getUserFrom()) && login.getUserId() != null
                && login.getUserId() > 0 && header != null && !header.isBlank();
        userId = valid ? login.getUserId() : 0L;
        name = valid ? login.getUserName() : null;
        authorization = valid ? header : null;
    }

    /** 强制租客登录并返回可信编号。 */
    public Long requireUser() {
        if (userId == 0) {
            throw new ServiceException("请先登录租客账号", ResultCode.TOKEN_INVALID.getCode());
        }
        return userId;
    }
}
