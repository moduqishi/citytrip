package com.citytrip.service;

import com.citytrip.model.entity.Poi;
import com.citytrip.service.geo.GeoPoint;
import com.citytrip.service.geo.GeoRouteEstimate;

import java.math.BigDecimal;
import java.util.List;

/**
 * 交通耗时服务接口，路线规划和分段重算通过它获取相邻 POI 的耗时、距离、费用和导航步骤。
 */
public interface TravelTimeService {

    /**
     * 接收起点 POI 和终点 POI，只返回交通分钟数，供旧调用点快速累加路线耗时。
     */
    int estimateTravelTimeMinutes(Poi from, Poi to);

    /**
     * 根据 from、to 估算交通耗时、距离或费用，供路线时间表使用。
     */
    default TravelLegEstimate estimateTravelLeg(Poi from, Poi to) {
        return new TravelLegEstimate(estimateTravelTimeMinutes(from, to), null, null);
    }

    /**
     * 根据 from、to、requestedMode 估算交通耗时、距离或费用，供路线时间表使用。
     */
    default TravelLegEstimate estimateTravelLeg(Poi from, Poi to, TravelModeRequest requestedMode) {
        return estimateTravelLeg(from, to);
    }

    /**
     * 单段交通估算结果，包含出行方式、耗时、距离、费用、路径点和导航步骤。
     */
    record TravelLegEstimate(int estimatedMinutes,
                             BigDecimal estimatedDistanceKm,
                             String transportMode,
                             List<GeoPoint> pathPoints,
                             GeoRouteEstimate detailedRoute) {

        /**
         * 接收简化交通估算字段，补齐默认路径点和详细路线对象后创建结果。
         */
        public TravelLegEstimate(int estimatedMinutes,
                                 BigDecimal estimatedDistanceKm,
                                 String transportMode) {
            this(estimatedMinutes, estimatedDistanceKm, transportMode, List.of(), null);
        }

        /**
         * 接收简化交通估算字段，补齐默认路径点和详细路线对象后创建结果。
         */
        public TravelLegEstimate(int estimatedMinutes,
                                 BigDecimal estimatedDistanceKm,
                                 String transportMode,
                                 List<GeoPoint> pathPoints) {
            this(estimatedMinutes, estimatedDistanceKm, transportMode, pathPoints, null);
        }

        public TravelLegEstimate {
            pathPoints = pathPoints == null ? List.of() : List.copyOf(pathPoints);
        }
    }
}
