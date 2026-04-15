package com.citytrip.service.domain.routing;

import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.service.impl.ItineraryRouteOptimizer;

import java.util.List;
import java.util.Objects;

/**
 * Transitional route-search engine for phase 1.
 *
 * <p>The public optimizer facade delegates through this interface now, so later
 * DP and Beam implementations can replace this adapter without changing
 * application callers.</p>
 */
public class LegacyRouteSearchEngine implements RouteSearchEngine {

    private final RouteRanker routeRanker;

    /**
     * 接收 routeRanker 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public LegacyRouteSearchEngine(RouteRanker routeRanker) {
        this.routeRanker = Objects.requireNonNull(routeRanker, "routeRanker");
    }

    /**
     * 把候选 POI 交给路线排序回调生成路线候选，保持旧接口兼容。
     */
    @Override
    public List<ItineraryRouteOptimizer.RouteOption> rankRoutes(List<Poi> candidates,
                                                                GenerateReqDTO request,
                                                                int maxStops) {
        return routeRanker.rankRoutes(candidates, request, maxStops);
    }

    /**
     * 路线排序回调接口，LegacyRouteSearchEngine 通过它比较候选路线优劣。
     */
    @FunctionalInterface
    public interface RouteRanker {
        /**
         * 根据 candidates、request、maxStops 生成并排序路线候选，供规划结果选择主路线和备选路线。
         */
        List<ItineraryRouteOptimizer.RouteOption> rankRoutes(List<Poi> candidates,
                                                             GenerateReqDTO request,
                                                             int maxStops);
    }
}
