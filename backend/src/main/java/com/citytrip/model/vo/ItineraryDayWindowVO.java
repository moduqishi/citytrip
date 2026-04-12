package com.citytrip.model.vo;

import lombok.Data;

/**
 * ItineraryDayWindowVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 dayNo、startTime、endTime、overflowMinutes。
 */
@Data
public class ItineraryDayWindowVO {
    private Integer dayNo;
    private String startTime;
    private String endTime;
    private Integer overflowMinutes;
}
