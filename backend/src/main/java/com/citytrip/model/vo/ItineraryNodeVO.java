package com.citytrip.model.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * ItineraryNodeVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 nodeKey、dayNo、stepOrder、poiId、poiName、category、district、address 等。
 */
@Data
public class ItineraryNodeVO {
    private String nodeKey;
    private Integer dayNo;
    private Integer stepOrder;
    private Long poiId;
    private String poiName;
    private String category;
    private String district;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String startTime;
    private String endTime;
    private Integer stayDuration;

    /**
     * 从上一站到本节点的交通分钟数，用于前端展示段耗时和累加总时长。
     */
    private Integer travelTime;
    /**
     * 从上一站到本节点采用的交通方式文案，例如步行、骑行、公交或打车。
     */
    private String travelTransportMode;
    /**
     * 从上一站到本节点的路线距离（公里），由高德或本地估算返回。
     */
    private BigDecimal travelDistanceKm;
    /**
     * 上一段交通的简短说明，前端在行程卡片中展示。
     */
    private String travelNarrative;
    /**
     * 上一段交通的地图折线坐标点，用于前端 AMap 绘制 route polyline。
     */
    private List<RoutePathPointVO> routePathPoints;
    /**
     * 上一段交通的导航详情，包含总览、步骤、费用和路径点。
     */
    private SegmentRouteGuideVO segmentRouteGuide;

    /**
     * 当天出发点到第一站的交通方式，单独展示在每日首站。
     */
    private String departureTransportMode;
    /**
     * 当天出发点到第一站的交通分钟数。
     */
    private Integer departureTravelTime;
    /**
     * 当天出发点到第一站的路线距离（公里）。
     */
    private BigDecimal departureDistanceKm;

    private BigDecimal cost;
    private String sysReason;
    private Map<String, Double> scoreBreakdown;
    private String sourceType;
    private String operatingStatus;
    private String statusNote;
    private LocalDateTime statusUpdatedAt;
    private List<String> warmTipCandidates;
    private String selectedWarmTip;
    private List<String> nearbyHotels;
    private List<String> nearbyFoods;
    private List<String> nearbyShops;
}
