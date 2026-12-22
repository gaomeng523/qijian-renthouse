package com.meng.mengcommondomain.constants;

/**
 * 发送短信的常量
 */
public class MessageConstants {

    /**
     * 发送短信成功的响应码
     */
    public static final String SMS_MSG_OK = "OK";

    /**
     * 短信发送次数的key
     */
    public static final String SMS_CODE_TIMES_KEY = "sms:times:";

    /**
     * 短信验证码的key
     */
    public static final String SMS_CODE_KEY = "sms:code:";

    /**
     * 短信验证码频繁发送的key
     */
    public static final String SMS_INTERVAL_KEY = "sms:interval:";

    /**
     * 单个验证码允许的错误次数
     */
    public static final int SMS_ERROR_LIMIT = 5;

    /**
     * 默认验证码的长度
     */
    public static final int DEFAULT_SMS_LENGTH = 6;

    /**
     * 仅供测试手机号使用的验证码
     */
    public static final String DEFAULT_SMS_CODE = "123456";
}
