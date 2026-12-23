package com.meng.mengaiservice.config;

import com.meng.mengcommondomain.domain.ResultCode;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 业务端再次校验管理员身份，防止普通租客访问索引与知识库运维入口。 */
@Component
public class AiAdminInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    @Resource
    private TokenService tokenService;

    /** 仅拦截管理端路径。 */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/admin/**");
    }

    /** 校验令牌关联的系统账号。 */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        LoginUserDTO user = tokenService.getLoginUser(request);
        if (user == null || user.getUserId() == null) {
            throw new ServiceException(ResultCode.TOKEN_INVALID);
        }
        if (!"sys".equals(user.getUserFrom())) {
            throw new ServiceException(ResultCode.ACCESS_DENIED);
        }
        return true;
    }
}
