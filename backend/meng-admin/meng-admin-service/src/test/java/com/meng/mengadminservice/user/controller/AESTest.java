package com.meng.mengadminservice.user.controller;

import cn.hutool.crypto.digest.DigestUtil;
import com.meng.mengadminservice.MengAdminServiceApplication;
import com.meng.mengcommoncore.utils.AESUtil;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = MengAdminServiceApplication.class)
public class AESTest {

    @Test
    void aesTest() {
        String phoneNumber = "13900000000";
        System.out.println(AESUtil.encryptHex(phoneNumber));
        String password = "example-only";
        System.out.println(AESUtil.encryptHex(password));
        System.out.println(DigestUtil.sha256Hex(password));
    }
}
