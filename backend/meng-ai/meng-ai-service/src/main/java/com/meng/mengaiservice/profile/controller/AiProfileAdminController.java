package com.meng.mengaiservice.profile.controller;

import com.meng.mengaiservice.profile.domain.vo.TenantProfileVO;
import com.meng.mengaiservice.profile.service.IProfileService;
import com.meng.mengcommondomain.domain.R;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 管理员查看租客偏好。 */
@RestController
@RequestMapping("/admin/profile")
public class AiProfileAdminController {

    @Resource
    private IProfileService profiles;

    /** 未提取时 data 为空。 */
    @GetMapping("/{userId}")
    public R<TenantProfileVO> profile(@PathVariable("userId") Long userId) {
        return R.ok(profiles.find(userId));
    }
}
