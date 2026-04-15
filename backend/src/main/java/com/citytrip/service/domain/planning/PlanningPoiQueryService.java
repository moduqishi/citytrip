package com.citytrip.service.domain.planning;

import com.citytrip.mapper.PoiMapper;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.ItineraryNodeVO;
import com.citytrip.service.impl.ItineraryRouteOptimizer;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 规划候选 POI 查询服务，统一从 poi 表按天气、步行强度、城市和 ID 顺序读取候选点。
 */
@Service
public class PlanningPoiQueryService {
    private static final int PLANNING_POOL_FETCH_LIMIT = 240;

    private final PoiMapper poiMapper;
    private final ItineraryRouteOptimizer routeOptimizer;

    /**
     * 接收 poiMapper、routeOptimizer 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public PlanningPoiQueryService(PoiMapper poiMapper, ItineraryRouteOptimizer routeOptimizer) {
        this.poiMapper = poiMapper;
        this.routeOptimizer = routeOptimizer;
    }

    /**
     * 根据 req 批量加载关联数据，减少上层循环查询。
     */
    public List<Poi> loadPlanningPool(GenerateReqDTO req) {
        GenerateReqDTO normalized = routeOptimizer.normalizeRequest(req);
        boolean rainy = normalized != null && Boolean.TRUE.equals(normalized.getIsRainy());
        String walkingLevel = normalized == null ? null : normalized.getWalkingLevel();
        boolean explicitCity = req != null
                && (StringUtils.hasText(req.getCityCode()) || StringUtils.hasText(req.getCityName()));
        List<Poi> raw = explicitCity
                ? poiMapper.selectPlanningCandidates(
                rainy,
                walkingLevel,
                normalized == null ? null : normalized.getCityCode(),
                normalized == null ? null : normalized.getCityName(),
                PLANNING_POOL_FETCH_LIMIT
        )
                : poiMapper.selectPlanningCandidates(
                rainy,
                walkingLevel,
                PLANNING_POOL_FETCH_LIMIT
        );
        if (raw != null) {
            raw.stream()
                    .filter(Objects::nonNull)
                    .forEach(poi -> poi.setSourceType("local"));
        }
        return routeOptimizer.prepareCandidates(raw, normalized, true);
    }

    /**
     * 根据 nodes 批量加载关联数据，减少上层循环查询。
     */
    public List<Poi> loadOrderedPois(List<ItineraryNodeVO> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = nodes.stream()
                .map(ItineraryNodeVO::getPoiId)
                .filter(Objects::nonNull)
                .toList();
        return loadOrderedPoisByIds(ids);
    }

    /**
     * 根据 ids 批量加载关联数据，减少上层循环查询。
     */
    public List<Poi> loadOrderedPoisByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<Poi> fetched = poiMapper.selectBatchIds(ids);
        if (fetched == null || fetched.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Poi> byId = fetched.stream()
                .filter(Objects::nonNull)
                .filter(poi -> poi.getId() != null)
                .peek(poi -> poi.setSourceType("local"))
                .collect(Collectors.toMap(Poi::getId, poi -> poi, (left, right) -> left));

        List<Poi> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            Poi poi = byId.get(id);
            if (poi != null) {
                ordered.add(poi);
            }
        }
        return ordered;
    }
}
