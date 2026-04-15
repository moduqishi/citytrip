package com.citytrip.service.geo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 地图路线估算结果，承载高德或本地估算返回的耗时、距离、费用、路径点和步骤。
 */
public record GeoRouteEstimate(Integer durationMinutes,
                               BigDecimal distanceKm,
                               String transportMode,
                               List<GeoPoint> pathPoints,
                               List<GeoRouteStep> steps) {

    /**
     * 接收路线耗时、距离、方式、轨迹和步骤，补齐空集合后供前端导航展示。
     */
    public GeoRouteEstimate(Integer durationMinutes,
                            BigDecimal distanceKm,
                            String transportMode) {
        this(durationMinutes, distanceKm, transportMode, List.of(), List.of());
    }

    /**
     * 接收路线耗时、距离、方式、轨迹和步骤，补齐空集合后供前端导航展示。
     */
    public GeoRouteEstimate(Integer durationMinutes,
                            BigDecimal distanceKm,
                            String transportMode,
                            List<GeoPoint> pathPoints) {
        this(durationMinutes, distanceKm, transportMode, pathPoints, List.of());
    }

    public GeoRouteEstimate {
        pathPoints = pathPoints == null ? List.of() : List.copyOf(pathPoints);
        steps = steps == null ? List.of() : List.copyOf(steps);
    }
}
