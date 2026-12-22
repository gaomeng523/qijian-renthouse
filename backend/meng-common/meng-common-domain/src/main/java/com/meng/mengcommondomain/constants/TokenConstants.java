package com.meng.mengcommondomain.constants;

/**
 * token相关常量
 */
public class TokenConstants {

    /**
     * 令牌的秘钥
     */
    public final static String SECRET = java.util.Objects.requireNonNull(System.getenv("QIJIAN_JWT_SECRET"), "QIJIAN_JWT_SECRET");

    /**
     * 令牌前缀
     */
    public final static String PREFIX = "Bearer ";

    /**
     * 登录token   缓存的key
     */
    public final static String LOGIN_TOKEN_KEY = "logintoken:";
}
