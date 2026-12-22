package com.meng.mengportalservice.user.controller;
import com.meng.mengcommondomain.constants.MessageConstants;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonmessage.service.CaptchaService;
import com.meng.mengportalservice.MengPortalServiceApplication;
import com.meng.mengportalservice.user.entity.dto.CodeLoginDTO;
import com.meng.mengportalservice.user.entity.dto.WechatLoginDTO;
import com.meng.mengportalservice.user.service.IUserService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * C端用户服务单元测试
 */
@SpringBootTest(classes = MengPortalServiceApplication.class, properties = {"sms.send-message=false", "sms.mock-phones=13800000000,13800000001"})
public class UserControllerTest {

    @Autowired
    private IUserService userService;

    @Autowired
    private CaptchaService captchaService;

    @Test
    void login() {
        WechatLoginDTO wechatLoginDTO = new WechatLoginDTO();
        wechatLoginDTO.setOpenId("123456789");
        Assertions.assertTrue(userService.login(wechatLoginDTO) != null);
    }

    @Test
    void captcha() {
        Assertions.assertThrows(ServiceException.class, () -> captchaService.sendCode("13800000002"));
    }

    @Test
    void sendCode() {
        Assertions.assertDoesNotThrow(() -> userService.sendCode("13800000001"));
        Assertions.assertThrows(ServiceException.class, () -> userService.sendCode("13800000001"));
    }

    @Test
    void loginByCode() {
        String phone = "13800000000";
        captchaService.sendCode(phone);
        CodeLoginDTO codeLoginDTO = new CodeLoginDTO();
        codeLoginDTO.setPhone(phone);
        codeLoginDTO.setCode(MessageConstants.DEFAULT_SMS_CODE);
        Assertions.assertNotNull(userService.login(codeLoginDTO));
        Assertions.assertThrows(ServiceException.class, () -> userService.login(codeLoginDTO));
    }
}
