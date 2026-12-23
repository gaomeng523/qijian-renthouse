package com.meng.mengcommondomain.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 响应码
 */
@AllArgsConstructor
@Getter
public enum ResultCode {

    //---------------------------2xx

    /**
     * 操作成功
     */
    SUCCESS                     (200000, "操作成功"),

    //------------------------4xx
    //400

    /**
     * 无效的参数
     */
    INVALID_PARA                      (400000, "无效的参数"),
    /**
     * 无效的验证码
     */
    INVALID_CODE                      (400001, "无效的验证码"),

    /**
     * 错误的验证码
     */
    ERROR_CODE                        (400002, "错误的验证码"),

    /**
     * 手机号格式错误
     */
    ERROR_PHONE_FORMAT                        (400003, "手机号格式错误"),

    /**
     * 超过每日发送次数限制
     */
    SEND_MSG_OVERLIMIT                        (400004, "超过每日发送次数限制"),

    /**
     * 无效的区划
     */
    INVALID_REGION                        (400005, "无效的区划"),

    /**
     * 参数类型不匹配
     */
    PARA_TYPE_MISMATCH                      (400006, "参数类型不匹配"),

    /**
     * 账号已停用，登录失败
     */
    USER_DISABLE                      (400007, "账号已停用，登录失败"),

    //401

    /**
     * 令牌不能为空
     */
    TOKEN_EMPTY                      (401000, "令牌不能为空"),

    /**
     * 令牌已过期或验证不正确！
     */
    TOKEN_INVALID                      (401001, "令牌已过期或验证不正确！"),

    /**
     * 令牌已过期！
     */
    TOKEN_OVERTIME                      (401002, "令牌已过期！"),

    /**
     * 登录状态已过期！
     */
    LOGIN_STATUS_OVERTIME                      (401003, "登录状态已过期！"),

    /**
     * 令牌验证失败！
     */
    TOKEN_CHECK_FAILED                      (401004, "令牌验证失败！"),


    //403

    /**
     * 无权执行此操作
     */
    ACCESS_DENIED                      (403000, "无权执行此操作"),

    /**
     * 当前环境未开放此手机号的短信登录
     */
    SMS_LOGIN_DISABLED                      (403001, "当前环境未开放此手机号的短信登录"),

    //404

    /**
     * 服务未找到！
     */
    SERVICE_NOT_FOUND                      (404000, "服务未找到"),

    URL_NOT_FOUND                      (404001, "url未找到"),

    /**
     * 记录不存在
     */
    DATA_NOT_FOUND                      (404002, "记录不存在"),

    //405

    /**
     * 请求方法不支持！
     */
    REQUEST_METNHOD_NOT_SUPPORTED                      (405000, "请求方法不支持"),

    //409

    /**
     * 该时段已预约此房源，请勿重复提交
     */
    APPOINTMENT_REPEAT                      (409001, "该时段已预约此房源，请勿重复提交"),

    /**
     * 房源不存在或状态已变更，请刷新后重试
     */
    HOUSE_STATUS_ERROR                      (409002, "房源不存在或状态已变更，请刷新后重试"),

    /**
     * 订单已支付，请勿重复操作
     */
    ORDER_ALREADY_PAID                      (409003, "订单已支付，请勿重复操作"),

    /**
     * 当前订单状态不允许此操作
     */
    ORDER_STATUS_ERROR                      (409004, "当前订单状态不允许此操作"),

    /**
     * 该账单已支付
     */
    BILL_ALREADY_PAID                      (409005, "该账单已支付"),

    /**
     * 账单状态已变更，请刷新后重试
     */
    BILL_STATUS_ERROR                      (409006, "账单状态已变更，请刷新后重试"),

    /**
     * 预约状态已变更或不允许此操作，请刷新后重试
     */
    APPOINTMENT_STATUS_ERROR                      (409007, "预约状态已变更或不允许此操作，请刷新后重试"),

    /**
     * 数据已存在
     */
    DATA_CONFLICT                      (409008, "数据已存在"),

    //429

    /** 请求频率超过限制 */
    REQUEST_FREQUENT                      (429004, "请求过于频繁，请稍后再试"),

    /**
     * 验证码发送过于频繁
     */
    SMS_SEND_FREQUENT                      (429001, "验证码发送过于频繁"),

    /**
     * 验证码错误次数过多，请重新获取
     */
    SMS_VERIFY_OVERLIMIT                      (429002, "验证码错误次数过多，请重新获取"),

    /**
     * 超过每日发送次数限制
     */
    SMS_DAILY_LIMIT                      (429003, "超过每日发送次数限制"),

    //---------------------5xx

    /**
     * 服务繁忙请稍后重试！
     */
    ERROR                       (500000, "服务繁忙请稍后重试"),

    /**
     * 操作失败
     */
    FAILED                      (500001, "操作失败"),

    /**
     * 短信发送失败
     */
    SEND_MSG_FAILED                        (500002, "短信发送失败"),


    /**
     * 获取直传地址失败
     */
    PRE_SIGN_URL_FAILED                        (500003, "获取直传地址失败"),

    /**
     * 上传oss异常，请稍后重试
     */
    OSS_UPLOAD_FAILED                        (500004, "上传oss异常，请稍后重试"),

    /**
     * 获取地图数据失败，请稍后重试
     */
    QQMAP_QUERY_FAILED                        (500005, "获取地图数据失败，请稍后重试"),

    /**
     * 城市信息获取失败
     */
    QQMAP_CITY_UNKNOW                        (500006, "城市信息获取失败"),

    /**
     * 根据位置获取城市失败
     */
    QQMAP_LOCATE_FAILED                        (500007, "根据位置获取城市失败"),

    /**
     * 地图特性未开启
     */
    MAP_NOT_ENABLED                        (500008, "地图特性未开启,开启方式参考使用手册"),

    /**
     * 地图区划特性未开启
     */
    MAP_REGION_NOT_ENABLED                        (500009, "地图区划特性未开启,开启方式参考使用手册"),


    //---------------------枚举占位
    /**
     * 占位专用
     */
    RESERVED                  (99999999, "占位专用");

    /**
     * 响应码
     */
    private int code;

    /**
     * 响应消息
     */
    private String msg;
}
