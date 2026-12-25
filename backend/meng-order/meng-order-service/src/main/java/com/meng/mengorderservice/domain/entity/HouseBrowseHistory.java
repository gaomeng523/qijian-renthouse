package com.meng.mengorderservice.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("house_browse_history")
public class HouseBrowseHistory implements HouseSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long houseId;

    private String houseTitle;

    private BigDecimal housePrice;

    private String coverImage;

    private LocalDateTime browseTime;

    // 仅列表查询时补充，不写入快照表
    @TableField(exist = false)
    private BigDecimal currentPrice;

    @TableField(exist = false)
    private String currentStatus;

    @TableField(exist = false)
    private String cityName;

    @TableField(exist = false)
    private String regionName;

    @TableField(exist = false)
    private String communityName;

    @TableField(exist = false)
    private BigDecimal area;

    @TableField(exist = false)
    private String roomNum;

    @TableField(exist = false)
    private String roomNumName;

    @TableField(exist = false)
    private String rentType;

    @TableField(exist = false)
    private String rentTypeName;
}
