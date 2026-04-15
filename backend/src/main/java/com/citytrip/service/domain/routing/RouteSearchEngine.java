package com.citytrip.service.domain.routing;

import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.service.impl.ItineraryRouteOptimizer;

import java.util.List;

/**
 * 路线搜索引擎接口，抽象从候选 POI 中生成路线候选列表的能力。
 */
public interface RouteSearchEngine {
    /**
     * 接收候选 POI、规划请求和最大站点数，返回按评分排序的路线候选。
     */
    List<ItineraryRouteOptimizer.RouteOption> rankRoutes(List<Poi> candidates, GenerateReqDTO request, int maxStops);
}
