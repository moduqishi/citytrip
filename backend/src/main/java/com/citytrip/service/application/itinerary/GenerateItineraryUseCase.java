package com.citytrip.service.application.itinerary;

import com.citytrip.service.domain.planning.RouteAnalysisService;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.service.impl.ItineraryRouteOptimizer;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.impl.PlanningOrchestrator;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * 路线生成用例，串联规划编排器和保存仓库，把生成结果落库后返回给前端。
 */
@Service
public class GenerateItineraryUseCase {

    private static final Logger log = LoggerFactory.getLogger(GenerateItineraryUseCase.class);

    private final PlanningOrchestrator planningOrchestrator;
    private final RouteAnalysisService routeAnalysisService;
    private final SavedItineraryCommandService savedItineraryCommandService;

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    public GenerateItineraryUseCase(PlanningOrchestrator planningOrchestrator,
                                    RouteAnalysisService routeAnalysisService,
                                    SavedItineraryCommandService savedItineraryCommandService) {
        this.planningOrchestrator = planningOrchestrator;
        this.routeAnalysisService = routeAnalysisService;
        this.savedItineraryCommandService = savedItineraryCommandService;
    }

    /**
     * 接收用户 ID 和规划请求，调用规划编排器生成路线并保存到 saved_itinerary。
     */
    public ItineraryVO generate(Long userId, GenerateReqDTO req) {
        PlanningOrchestrator.PlanningResult planningResult = planningOrchestrator.generate(
                userId,
                req,
                this::buildPrimaryItinerary
        );
        if (!planningResult.success() && planningResult.itinerary() != null) {
            applyFailureReason(planningResult.itinerary(), planningResult.failReason());
        }

        ItineraryVO itinerary = savedItineraryCommandService.save(
                userId,
                null,
                planningResult.normalizedRequest(),
                planningResult.itinerary()
        );

        log.info("itinerary generated, userId={}, itineraryId={}, success={}",
                userId,
                itinerary != null ? itinerary.getId() : null,
                planningResult.success());
        return itinerary;
    }

    /**
     * 根据 snapshot 组装下游需要的对象、查询条件或展示文案。
     */
    private ItineraryVO buildPrimaryItinerary(PlanningOrchestrator.RoutePlanningSnapshot snapshot) {
        List<ItineraryRouteOptimizer.RouteOption> ranked = snapshot.rankedRoutes();
        if (ranked == null || ranked.isEmpty()) {
            ItineraryVO empty = new ItineraryVO();
            empty.setOriginalReq(snapshot.normalizedRequest());
            empty.setNodes(Collections.emptyList());
            empty.setTotalCost(java.math.BigDecimal.ZERO);
            empty.setTotalDuration(0);
            empty.setRecommendReason("当前条件下暂无可用路线。");
            empty.setAlerts(List.of("没有找到符合时间窗和偏好的候选点位，请放宽条件后重试。"));
            return empty;
        }
        RouteAnalysisService.RouteAnalysis analysis = routeAnalysisService.analyzeRoute(
                ranked.get(0),
                snapshot.normalizedRequest(),
                Collections.emptyMap()
        );
        ItineraryVO itinerary = new ItineraryVO();
        itinerary.setOriginalReq(snapshot.normalizedRequest());
        itinerary.setNodes(analysis.nodes());
        itinerary.setTotalDuration(analysis.totalDuration());
        itinerary.setTotalCost(analysis.totalCost());
        itinerary.setAlerts(analysis.alerts());
        return itinerary;
    }

    /**
     * 把规划失败原因写入 ItineraryVO，供前端结果页提示用户。
     */
    private void applyFailureReason(ItineraryVO itinerary, String failReason) {
        if (failReason == null || failReason.isBlank()) {
            return;
        }
        itinerary.setRecommendReason(failReason);
        List<String> alerts = itinerary.getAlerts() == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(itinerary.getAlerts());
        if (!alerts.contains(failReason)) {
            alerts.add(0, failReason);
        }
        itinerary.setAlerts(alerts);
    }
}
