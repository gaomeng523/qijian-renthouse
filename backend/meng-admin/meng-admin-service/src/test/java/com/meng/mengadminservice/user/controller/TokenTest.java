package com.meng.mengadminservice.user.controller;

import com.meng.mengadminservice.MengAdminServiceApplication;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = MengAdminServiceApplication.class)
public class TokenTest {
    @Autowired
    private TokenService tokenService;

    @Test
    void tokenTest() {
        LoginUserDTO loginUserDTO = new LoginUserDTO();
        loginUserDTO.setUserId(100L);
        loginUserDTO.setUserName("zhangSan");
        loginUserDTO.setUserFrom("sys");
        tokenService.createToken(loginUserDTO);
    }
}
