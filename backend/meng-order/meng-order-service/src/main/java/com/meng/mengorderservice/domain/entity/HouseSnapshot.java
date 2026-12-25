package com.meng.mengorderservice.domain.entity;

import java.math.BigDecimal;

/** 收藏和浏览足迹共用的房源快照字段。 */
public interface HouseSnapshot {

    Long getHouseId();

    String getHouseTitle();

    void setHouseTitle(String title);

    BigDecimal getHousePrice();

    void setHousePrice(BigDecimal price);

    String getCoverImage();

    void setCoverImage(String coverImage);

    void setCurrentPrice(BigDecimal currentPrice);

    void setCurrentStatus(String currentStatus);

    void setCityName(String cityName);

    void setRegionName(String regionName);

    void setCommunityName(String communityName);

    void setArea(BigDecimal area);

    void setRoomNum(String roomNum);

    void setRoomNumName(String roomNumName);

    void setRentType(String rentType);

    void setRentTypeName(String rentTypeName);
}
