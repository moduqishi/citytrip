package com.citytrip.service.geo;

import java.util.List;

/**
 * 地图路线单步导航信息，描述道路、动作、距离、耗时和该步骤轨迹点。
 */
public record GeoRouteStep(String instruction,
                           String type,
                           Integer distanceMeters,
                           Integer durationMinutes,
                           String lineName,
                           String fromStation,
                           String toStation,
                           String entranceName,
                           String exitName,
                           Integer stopCount,
                           List<GeoPoint> pathPoints) {

    public GeoRouteStep {
        pathPoints = pathPoints == null ? List.of() : List.copyOf(pathPoints);
    }
}
