package com.meng.menghouseapi.constants;

/**
 * 房源模块常量
 */
public class HouseConstants {

    /**
     * 房源状态：上架
     */
    public static final String STATUS_UP = "UP";

    /**
     * 房源状态：下架
     */
    public static final String STATUS_DOWN = "DOWN";

    /**
     * 房源状态：出租中
     */
    public static final String STATUS_RENTING = "RENTING";

    /**
     * 字典类型键
     */
    public static final String DICT_RENT_RANGE = "rent_range_list";
    public static final String DICT_RENT_TYPE = "rent_type_list";
    public static final String DICT_ROOM_NUM = "room_num_list";
    public static final String DICT_POSITION = "position_list";
    public static final String DICT_ROOM_TAG = "room_tag_list";
    public static final String DICT_DEVICE = "device_list";
    public static final String DICT_RENT_TIME = "rent_time";

    /**
     * 租金范围键值（与 sys_dictionary_data rent_range_list 对应）
     */
    public static final String RANGE_1 = "range_1";
    public static final String RANGE_2 = "range_2";
    public static final String RANGE_3 = "range_3";
    public static final String RANGE_4 = "range_4";
    public static final String RANGE_5 = "range_5";
    public static final String RANGE_6 = "range_6";

    /**
     * 逻辑删除标记
     */
    public static final int NOT_DELETED = 0;
    public static final int DELETED = 1;

    /**
     * 缓存 Key 前缀（Caffeine + Redis 二级缓存）
     */
    public static final String CACHE_HOUSE_DICT_KEY = "house:dict:map";
    public static final String CACHE_HOUSE_DETAIL_PREFIX = "house:detail:";
    public static final String CACHE_HOUSE_NULL_PREFIX = "house:null:";
    public static final String CACHE_HOUSE_CITY_COUNT_PREFIX = "house:city:count:";

    /**
     * 缓存过期时间（分钟）
     */
    public static final long CACHE_DICT_TTL_MINUTES = 60L;
    public static final long CACHE_DETAIL_TTL_MINUTES = 30L;
    public static final long CACHE_CITY_COUNT_TTL_MINUTES = 10L;
    public static final long CACHE_NULL_TTL_MINUTES = 2L;
}
