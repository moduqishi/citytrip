package com.citytrip.service.application.itinerary;

import com.citytrip.common.BadRequestException;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.dto.SegmentTravelReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.vo.ItineraryNodeVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.model.vo.SegmentRouteGuideVO;
import com.citytrip.service.TravelTimeService;
import com.citytrip.service.TravelModeRequest;
import com.citytrip.service.domain.planning.SegmentRouteGuideService;
import com.citytrip.service.impl.AmapTravelTimeServiceImpl;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * 分段交通计算用例，按用户选择的交通方式刷新某一段路线、时间和整条行程总计。
 */
@Service
public class ItinerarySegmentTravelUseCase {

    private final SavedItineraryRepository savedItineraryRepository;
    private final SavedItineraryCodec savedItineraryCodec;
    private final SavedItineraryCommandService savedItineraryCommandService;
    private final AmapTravelTimeServiceImpl amapTravelTimeService;
    private final SegmentRouteGuideService segmentRouteGuideService;

    /**
     * 接收 savedItineraryRepository、savedItineraryCodec、savedItineraryCommandService、amapTravelTimeService、segmentRouteGuideService 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    public ItinerarySegmentTravelUseCase(SavedItineraryRepository savedItineraryRepository,
                                         SavedItineraryCodec savedItineraryCodec,
                                         SavedItineraryCommandService savedItineraryCommandService,
                                         AmapTravelTimeServiceImpl amapTravelTimeService,
                                         SegmentRouteGuideService segmentRouteGuideService) {
        this.savedItineraryRepository = savedItineraryRepository;
        this.savedItineraryCodec = savedItineraryCodec;
        this.savedItineraryCommandService = savedItineraryCommandService;
        this.amapTravelTimeService = amapTravelTimeService;
        this.segmentRouteGuideService = segmentRouteGuideService;
    }

    /**
     * 按用户、行程和段索引重新计算交通段，并保存更新后的行程 JSON。
     */
    public ItineraryVO calculate(Long userId, Long itineraryId, Integer segmentIndex) {
        return calculate(userId, itineraryId, segmentIndex, null);
    }

    /**
     * 按用户、行程和段索引重新计算交通段，并保存更新后的行程 JSON。
     */
    public ItineraryVO calculate(Long userId, Long itineraryId, Integer segmentIndex, SegmentTravelReqDTO req) {
        int index = segmentIndex == null ? -1 : segmentIndex;
        if (index < 0) {
            throw new BadRequestException("segmentIndex must be non-negative");
        }
        TravelModeRequest requestedMode = TravelModeRequest.fromCode(req == null ? null : req.mode());
        if (requestedMode.isAuto()) {
            throw new BadRequestException("\u8bf7\u9009\u62e9\u51fa\u884c\u65b9\u5f0f\u540e\u518d\u8ba1\u7b97\u8def\u7ebf");
        }

        SavedItinerary entity = savedItineraryRepository.requireOwned(userId, itineraryId);
        GenerateReqDTO request;
        ItineraryVO itinerary;
        try {
            request = savedItineraryCodec.readRequest(entity);
            itinerary = savedItineraryCodec.readItinerary(entity);
        } catch (JsonProcessingException ex) {
            throw new BadRequestException("The itinerary record is corrupted and cannot calculate travel guidance");
        }

        List<ItineraryNodeVO> nodes = itinerary == null ? null : itinerary.getNodes();
        if (nodes == null || nodes.isEmpty() || index >= nodes.size()) {
            throw new BadRequestException("segmentIndex is out of range");
        }

        ItineraryNodeVO toNode = nodes.get(index);
        boolean firstStopOfDay = isFirstStopOfDay(toNode, index);
        Poi from = firstStopOfDay ? buildDeparturePoi(request) : toPoi(nodes.get(index - 1));
        Poi to = toPoi(toNode);
        TravelTimeService.TravelLegEstimate selectedEstimate = amapTravelTimeService.estimateTravelLeg(from, to, requestedMode);
        applyEstimate(toNode, selectedEstimate, requestedMode, firstStopOfDay);
        recomputeSchedules(itinerary.getNodes(), request);
        refreshItineraryTotals(itinerary);
        return savedItineraryCommandService.save(userId, itineraryId, request, itinerary);
    }

    /**
     * 根据 node、index 判断当前业务条件是否成立。
     */
    private boolean isFirstStopOfDay(ItineraryNodeVO node, int index) {
        if (index <= 0) {
            return true;
        }
        return node != null && Integer.valueOf(1).equals(node.getStepOrder());
    }



    /**
     * 从被重算的交通段开始，重新推导后续节点的开始时间、结束时间和跨天顺序。
     */
    private void recomputeSchedules(List<ItineraryNodeVO> nodes, GenerateReqDTO request) {
        if (nodes == null || nodes.isEmpty()) {
            return;
        }
        int defaultStart = parseClockMinutes(request == null ? null : request.getStartTime(), 9 * 60);
        Integer currentDay = null;
        int cursor = defaultStart;
        for (ItineraryNodeVO node : nodes) {
            if (node == null) {
                continue;
            }
            int dayNo = node.getDayNo() == null ? 1 : Math.max(1, node.getDayNo());
            if (!Integer.valueOf(dayNo).equals(currentDay) || Integer.valueOf(1).equals(node.getStepOrder())) {
                currentDay = dayNo;
                cursor = defaultStart;
            }
            int travel = Math.max(0, node.getTravelTime() == null ? 0 : node.getTravelTime());
            int stay = resolveStayMinutes(node);
            int start = safeAdd(cursor, travel);
            int end = safeAdd(start, stay);
            node.setStartTime(formatClockMinutes(start));
            node.setEndTime(formatClockMinutes(end));
            cursor = end;
        }
    }

    /**
     * 根据 node 推导业务值，缺失时使用系统默认规则兜底。
     */
    private int resolveStayMinutes(ItineraryNodeVO node) {
        if (node == null) {
            return 0;
        }
        if (node.getStayDuration() != null && node.getStayDuration() > 0) {
            return node.getStayDuration();
        }
        int start = parseClockMinutes(node.getStartTime(), -1);
        int end = parseClockMinutes(node.getEndTime(), -1);
        if (start >= 0 && end >= start) {
            return end - start;
        }
        return 120;
    }

    /**
     * 遍历行程节点，重新汇总交通分钟数、游玩总时长和总费用。
     */
    private void refreshItineraryTotals(ItineraryVO itinerary) {
        if (itinerary == null) {
            return;
        }
        itinerary.setTotalDuration(totalDuration(itinerary.getNodes()));
    }


    /**
     * 把 nodes 转换成 Controller 或前端需要的返回对象。
     */
    private int totalTravelTime(List<ItineraryNodeVO> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ItineraryNodeVO node : nodes) {
            if (node != null && node.getTravelTime() != null && node.getTravelTime() > 0) {
                total = safeAdd(total, node.getTravelTime());
            }
        }
        return total;
    }

    /**
     * 把 nodes 转换成 Controller 或前端需要的返回对象。
     */
    private int totalDuration(List<ItineraryNodeVO> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ItineraryNodeVO node : nodes) {
            if (node == null) {
                continue;
            }
            total = safeAdd(total, Math.max(0, node.getTravelTime() == null ? 0 : node.getTravelTime()));
            total = safeAdd(total, resolveStayMinutes(node));
        }
        return total;
    }

    /**
     * 解析 value、fallback，转换成后续计算需要的结构化数据。
     */
    private int parseClockMinutes(String value, int fallback) {
        if (!StringUtils.hasText(value)) {
            return fallback;
        }
        String[] parts = value.trim().split(":");
        if (parts.length < 2) {
            return fallback;
        }
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || minute < 0 || minute > 59) {
                return fallback;
            }
            return hour * 60 + minute;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    /**
     * 把当天分钟数格式化为 HH:mm，写回节点的 startTime 或 endTime。
     */
    private String formatClockMinutes(int value) {
        int normalized = Math.floorMod(value, 24 * 60);
        return String.format("%02d:%02d", normalized / 60, normalized % 60);
    }

    /**
     * 安全处理 left、right，避免空值或异常数据影响主流程。
     */
    private int safeAdd(int left, int right) {
        long sum = (long) left + right;
        if (sum > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (sum < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) sum;
    }

    /**
     * 判断两个节点是否指向同一个 POI；没有 ID 时退化为名称和坐标比较。
     */
    private boolean sameNode(ItineraryNodeVO left, ItineraryNodeVO right) {
        if (left == null || right == null) {
            return false;
        }
        return Objects.equals(left.getDayNo(), right.getDayNo())
                && Objects.equals(left.getStepOrder(), right.getStepOrder())
                && Objects.equals(left.getPoiId(), right.getPoiId());
    }

    /**
     * 把 node、estimate、requestedMode、firstStop 中计算出的状态或展示字段写回目标对象。
     */
    private void applyEstimate(ItineraryNodeVO node,
                               TravelTimeService.TravelLegEstimate estimate,
                               TravelModeRequest requestedMode,
                               boolean firstStop) {
        if (node == null || estimate == null) {
            return;
        }
        node.setTravelTime(Math.max(estimate.estimatedMinutes(), 0));
        if (estimate.estimatedDistanceKm() != null) {
            node.setTravelDistanceKm(estimate.estimatedDistanceKm().setScale(1, RoundingMode.HALF_UP));
        }
        if (StringUtils.hasText(estimate.transportMode())) {
            node.setTravelTransportMode(estimate.transportMode().trim());
        }
        SegmentRouteGuideVO guide = segmentRouteGuideService.buildGuide(estimate);
        if (guide != null) {
            if (requestedMode != null) {
                guide.setRequestedMode(requestedMode.code());
            }
        }
        node.setSegmentRouteGuide(guide);
        node.setRoutePathPoints(guide == null ? List.of() : guide.getPathPoints());
        if (firstStop) {
            node.setDepartureTravelTime(node.getTravelTime());
            node.setDepartureDistanceKm(node.getTravelDistanceKm());
            node.setDepartureTransportMode(node.getTravelTransportMode());
        }
    }

    /**
     * 根据 request 组装下游需要的对象、查询条件或展示文案。
     */
    private Poi buildDeparturePoi(GenerateReqDTO request) {
        Poi poi = new Poi();
        poi.setId(-1L);
        poi.setName("CURRENT_LOCATION");
        poi.setCityName(request == null ? null : request.getCityName());
        if (request != null && request.getDepartureLatitude() != null && request.getDepartureLongitude() != null) {
            poi.setLatitude(BigDecimal.valueOf(request.getDepartureLatitude()));
            poi.setLongitude(BigDecimal.valueOf(request.getDepartureLongitude()));
        }
        return poi;
    }

    /**
     * 把 node 转换成 Controller 或前端需要的返回对象。
     */
    private Poi toPoi(ItineraryNodeVO node) {
        Poi poi = new Poi();
        if (node == null) {
            return poi;
        }
        poi.setId(node.getPoiId());
        poi.setName(node.getPoiName());
        poi.setCategory(node.getCategory());
        poi.setDistrict(node.getDistrict());
        poi.setAddress(node.getAddress());
        poi.setLatitude(node.getLatitude());
        poi.setLongitude(node.getLongitude());
        return poi;
    }
}
