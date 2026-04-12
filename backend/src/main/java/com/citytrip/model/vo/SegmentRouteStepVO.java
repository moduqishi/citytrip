package com.citytrip.model.vo;

import lombok.Data;

import java.util.List;

/**
 * SegmentRouteStepVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 stepOrder、type、instruction、distanceMeters、durationMinutes、lineName、fromStation、toStation 等。
 */
@Data
public class SegmentRouteStepVO {
    private Integer stepOrder;
    private String type;
    private String instruction;
    private Integer distanceMeters;
    private Integer durationMinutes;
    private String lineName;
    private String fromStation;
    private String toStation;
    private String entranceName;
    private String exitName;
    private Integer stopCount;
    private List<RoutePathPointVO> pathPoints;
}

