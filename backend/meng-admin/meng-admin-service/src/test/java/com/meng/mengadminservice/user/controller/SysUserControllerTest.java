package com.meng.mengadminservice.user.controller;

import com.meng.mengadminservice.MengAdminServiceApplication;
import com.meng.mengadminservice.user.domain.dto.PasswordLoginDTO;
import com.meng.mengadminservice.user.domain.dto.SysUserDTO;
import com.meng.mengadminservice.user.domain.dto.SysUserListReqDTO;
import com.meng.mengadminservice.user.service.ISysUserService;
import com.meng.mengcommonsecurity.domain.dto.TokenDTO;
import com.meng.mengcommoncore.utils.AESUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = MengAdminServiceApplication.class)
public class SysUserControllerTest {

    @Autowired
    private ISysUserService sysUserService;

    @Test
    void login() {
        PasswordLoginDTO passwordLoginDTO = new PasswordLoginDTO();
        passwordLoginDTO.setPhone("13900000000");
        passwordLoginDTO.setPassword(AESUtil.encryptHex(System.getenv("QIJIAN_ADMIN_PASSWORD")));
        Assertions.assertTrue(sysUserService.login(passwordLoginDTO).getAccessToken() != null);
    }

    @Test
    @Transactional
    void addOrEdit() {
        SysUserDTO sysUserDTO = new SysUserDTO();
        sysUserDTO.setPhoneNumber("13900000001");
        sysUserDTO.setPassword(java.util.UUID.randomUUID().toString().substring(0, 8));
        sysUserDTO.setIdentity("platform_admin");
        sysUserDTO.setStatus("enable");
        sysUserDTO.setNickName("zhangSan");
        Long userId = sysUserService.addOrEdit(sysUserDTO);
        sysUserDTO.setUserId(userId);
        sysUserDTO.setNickName("liSi");
        sysUserDTO.setRemark("这是李四");
        Assertions.assertTrue(sysUserService.addOrEdit(sysUserDTO) > 0L);
    }

    @Test
    void getUserList() {
        SysUserListReqDTO sysUserListReqDTO = new SysUserListReqDTO();
        sysUserListReqDTO.setPhoneNumber("13900000000");
        Assertions.assertTrue(sysUserService.getUserList(sysUserListReqDTO).size() == 1);
    }
}
