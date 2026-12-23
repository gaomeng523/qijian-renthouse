package com.meng.mengaiapi.constants;

/** 房源同步使用 RabbitMQ 默认直连交换机，路由键等于持久队列名。 */
public final class AiMqConstants {

    public static final String HOUSE_VECTOR_QUEUE = "meng.ai.house.vector.sync";
    /** 登录租客导购画像提取队列。 */
    public static final String PROFILE_QUEUE = "meng.ai.profile.extract";
    public static final String UPSERT = "UPSERT";
    public static final String DELETE = "DELETE";

    private AiMqConstants() {
    }
}
