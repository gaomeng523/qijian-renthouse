package com.meng.mengorderapi.domain.vo;

import lombok.Data;
import java.util.List;

/** 未取消预约概况，不返回其他租客资料 */
@Data
public class AppointmentConflictVO {

    /** 目标时间段该房源是否已有预约 */
    private boolean houseConflict;

    /** 目标时间段本人在任意房源是否已有预约 */
    private boolean userConflict;

    /** 未来七天房源占用时间，北京时间 yyyy-MM-dd HH:mm:ss，无则空列表 */
    private List<String> houseTimes;

    /** 未来七天本人预约时间，北京时间 yyyy-MM-dd HH:mm:ss，无则空列表 */
    private List<String> userTimes;
}
