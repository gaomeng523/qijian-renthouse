package com.meng.mengaiservice.monitor.controller;

import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.QdrantStore;
import com.meng.mengaiservice.monitor.domain.vo.AiHealthVO;
import com.meng.mengcommondomain.domain.R;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 免登录依赖探活，不返回配置内容。 */
@RestController
public class HealthController {

    @Resource
    private AiProperties properties;

    @Resource
    private QdrantStore store;

    /** 返回服务状态、密钥配置标记和向量服务连通性。 */
    @GetMapping("/nologin/health")
    public R<AiHealthVO> health() {
        AiHealthVO result = new AiHealthVO();
        result.setApiKeyConfigured(properties.getDashscope().configured());
        result.setQdrantOnline(store.online());
        result.setStatus(result.isApiKeyConfigured() && result.isQdrantOnline() ? "UP" : "DEGRADED");
        return R.ok(result);
    }
}
