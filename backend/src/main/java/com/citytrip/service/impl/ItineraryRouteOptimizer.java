package com.citytrip.service.impl;

import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.service.PoiService;
import com.citytrip.service.TravelTimeService;
import com.citytrip.service.domain.planning.CandidatePreparationService;
import com.citytrip.service.domain.planning.ItineraryRequestNormalizer;
import com.citytrip.service.domain.scoring.DefaultPoiScoringStrategy;
import com.citytrip.service.domain.routing.LegacyRouteSearchEngine;
import com.citytrip.service.domain.routing.RouteSearchEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 面向小规模 POI 数据集的可解释路线规划器。
 *
 * <p>当前项目只有约 20 条 POI，使用 DP / Beam Search 会增加答辩和维护负担。
 * 这里改为“偏好打分 + 最近邻 + 营业时间约束”：从出发点开始，每一步选择距离当前点最近、
 * 且能在用户时间窗内完成游览的下一个 POI。</p>
 */
@Component
public class ItineraryRouteOptimizer {

    public static final int DEFAULT_START_MINUTE = 9 * 60;
    public static final int DEFAULT_END_MINUTE = 18 * 60;
    public static final String DEFAULT_CITY_NAME = "成都";

    private static final int CANDIDATE_LIMIT = 20;
    private static final double SCORE_TIE_BREAKER_WEIGHT = 0.05D;

    private final PoiService poiService;
    private final TravelTimeService travelTimeService;
    private final ItineraryRequestNormalizer requestNormalizer;
    private final DefaultPoiScoringStrategy scoringStrategy;
    private final CandidatePreparationService candidatePreparationService;
    private final RouteSearchEngine routeSearchEngine;

    /**
     * 接收 poiService、travelTimeService 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public ItineraryRouteOptimizer(PoiService poiService, TravelTimeService travelTimeService) {
        this(poiService, travelTimeService, new ItineraryRequestNormalizer(), null, null);
    }

    /**
     * 接收 poiService、travelTimeService、requestNormalizer、scoringStrategy、candidatePreparationService 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    @Autowired
    public ItineraryRouteOptimizer(PoiService poiService,
                                   TravelTimeService travelTimeService,
                                   ItineraryRequestNormalizer requestNormalizer,
                                   DefaultPoiScoringStrategy scoringStrategy,
                                   CandidatePreparationService candidatePreparationService) {
        this.poiService = poiService;
        this.travelTimeService = travelTimeService;
        this.requestNormalizer = requestNormalizer == null ? new ItineraryRequestNormalizer() : requestNormalizer;
        this.scoringStrategy = scoringStrategy == null
                ? new DefaultPoiScoringStrategy(this.requestNormalizer)
                : scoringStrategy;
        this.candidatePreparationService = candidatePreparationService == null
                ? new CandidatePreparationService(poiService, this.requestNormalizer, this.scoringStrategy)
                : candidatePreparationService;
        this.routeSearchEngine = new LegacyRouteSearchEngine(this::rankRoutesInternal);
    }

    /**
     * 规范化 req，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    public GenerateReqDTO normalizeRequest(GenerateReqDTO req) {
        return requestNormalizer.normalize(req);
    }

    /**
     * 接收候选 POI、规划请求和数量限制，去重、评分并筛掉不可用候选。
     */
    public List<Poi> prepareCandidates(List<Poi> source, GenerateReqDTO req, boolean applyLimit) {
        List<Poi> prepared = candidatePreparationService.prepareCandidates(source, req, false);
        if (!applyLimit || prepared.size() <= CANDIDATE_LIMIT) {
            return prepared;
        }
        return new ArrayList<>(prepared.subList(0, CANDIDATE_LIMIT));
    }

    /**
     * 从候选 POI 中选择评分最高且满足时间窗口、预算和必去约束的一条路线。
     */
    public RouteOption bestRoute(List<Poi> candidates, GenerateReqDTO req, int maxStops) {
        List<RouteOption> ranked = rankRoutes(candidates, req, maxStops);
        return ranked.isEmpty() ? new RouteOption(Collections.emptyList(), "", 0D) : ranked.get(0);
    }

    /**
     * 基于候选 POI 生成多条路线，并按必去覆盖、评分、距离和成本排序。
     */
    public List<RouteOption> rankRoutes(List<Poi> candidates, GenerateReqDTO req, int maxStops) {
        return routeSearchEngine.rankRoutes(candidates, req, maxStops);
    }

    /**
     * 在候选 POI 中多次选点生成路线候选，并按评分、必去覆盖和成本排序。
     */
    private List<RouteOption> rankRoutesInternal(List<Poi> candidates, GenerateReqDTO req, int maxStops) {
        if (candidates == null || candidates.isEmpty() || maxStops <= 0) {
            return Collections.emptyList();
        }
        GenerateReqDTO normalized = normalizeRequest(req);
        List<Poi> available = candidates.stream()
                .filter(Objects::nonNull)
                .filter(poi -> !Boolean.FALSE.equals(poi.getAvailableOnTripDate()))
                .sorted(Comparator
                        .comparingDouble((Poi poi) -> -scoreOf(poi))
                        .thenComparing(poi -> poi.getId() == null ? Long.MAX_VALUE : poi.getId()))
                .collect(Collectors.toCollection(ArrayList::new));
        if (available.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> mustVisitKeywords = requestNormalizer.normalizeMustVisitPoiNames(normalized.getMustVisitPoiNames());
        if (!mustVisitKeywords.isEmpty() && available.stream().noneMatch(poi -> matchesAnyMustVisit(poi, mustVisitKeywords))) {
            return Collections.emptyList();
        }

        int startMinute = parseTimeMinutes(normalized.getStartTime(), DEFAULT_START_MINUTE);
        int endMinute = parseTimeMinutes(normalized.getEndTime(), DEFAULT_END_MINUTE);
        int boundedMaxStops = Math.min(maxStops, available.size());
        Poi current = buildDeparturePoi(normalized);
        int cursor = startMinute;
        List<Poi> remaining = new ArrayList<>(available);
        List<Poi> path = new ArrayList<>();
        Set<String> coveredMustVisit = new HashSet<>();
        double utility = 0D;

        while (!remaining.isEmpty() && path.size() < boundedMaxStops) {
            Poi next = chooseNext(current, remaining, normalized, cursor, endMinute, mustVisitKeywords, coveredMustVisit);
            if (next == null) {
                break;
            }
            TravelTimeService.TravelLegEstimate leg = estimateLeg(current, next);
            int travel = Math.max(0, leg == null ? 0 : leg.estimatedMinutes());
            int arrival = safeAddMinutes(cursor, travel);
            int visitStart = Math.max(arrival, resolveOpenMinute(next, startMinute));
            int stay = normalizeStayDuration(next.getStayDuration());
            int visitEnd = safeAddMinutes(visitStart, stay);

            utility += scoreOf(next) - travel * 0.15D - Math.max(0, visitStart - arrival) * 0.05D;
            path.add(next);
            markMustVisitCovered(next, mustVisitKeywords, coveredMustVisit);
            remaining.remove(next);
            current = next;
            cursor = visitEnd;
        }

        if (!mustVisitKeywords.isEmpty() && coveredMustVisit.size() < mustVisitKeywords.size()) {
            return Collections.emptyList();
        }
        if (path.isEmpty()) {
            return Collections.emptyList();
        }

        List<RouteOption> options = new ArrayList<>();
        options.add(new RouteOption(path, buildSignature(path), utility));
        return options;
    }

    /**
     * 根据当前位置、距离、营业时间、必去覆盖和评分选择下一站 POI。
     */
    private Poi chooseNext(Poi current,
                           List<Poi> remaining,
                           GenerateReqDTO req,
                           int cursor,
                           int endMinute,
                           List<String> mustVisitKeywords,
                           Set<String> coveredMustVisit) {
        boolean shouldPreferMustVisit = mustVisitKeywords != null
                && coveredMustVisit != null
                && coveredMustVisit.size() < mustVisitKeywords.size()
                && remaining.stream().anyMatch(poi -> matchesUncoveredMustVisit(poi, mustVisitKeywords, coveredMustVisit));
        return remaining.stream()
                .filter(poi -> fitsTimeWindow(current, poi, cursor, endMinute))
                .sorted((left, right) -> compareNextPoi(current, left, right, shouldPreferMustVisit, mustVisitKeywords, coveredMustVisit))
                .findFirst()
                .orElse(null);
    }

    /**
     * 比较两个候选下一站，优先考虑距离、营业时间、必去命中和 POI 分数。
     */
    private int compareNextPoi(Poi current,
                               Poi left,
                               Poi right,
                               boolean preferMustVisit,
                               List<String> mustVisitKeywords,
                               Set<String> coveredMustVisit) {
        if (preferMustVisit) {
            boolean leftMust = matchesUncoveredMustVisit(left, mustVisitKeywords, coveredMustVisit);
            boolean rightMust = matchesUncoveredMustVisit(right, mustVisitKeywords, coveredMustVisit);
            if (leftMust != rightMust) {
                return leftMust ? -1 : 1;
            }
        }
        double leftDistance = distanceKm(current, left);
        double rightDistance = distanceKm(current, right);
        int byDistance = Double.compare(leftDistance, rightDistance);
        if (byDistance != 0) {
            return byDistance;
        }
        int byScore = Double.compare(scoreOf(right), scoreOf(left));
        if (byScore != 0) {
            return byScore;
        }
        Long leftId = left == null ? Long.MAX_VALUE : left.getId();
        Long rightId = right == null ? Long.MAX_VALUE : right.getId();
        return Long.compare(leftId == null ? Long.MAX_VALUE : leftId, rightId == null ? Long.MAX_VALUE : rightId);
    }

    /**
     * 判断候选 POI 的到达、停留和离开时间是否落在当天可游玩窗口内。
     */
    private boolean fitsTimeWindow(Poi from, Poi to, int cursor, int endMinute) {
        TravelTimeService.TravelLegEstimate leg = estimateLeg(from, to);
        int travel = Math.max(0, leg == null ? 0 : leg.estimatedMinutes());
        int arrival = safeAddMinutes(cursor, travel);
        int open = resolveOpenMinute(to, DEFAULT_START_MINUTE);
        int close = resolveCloseMinute(to, endMinute);
        int visitStart = Math.max(arrival, open);
        int visitEnd = safeAddMinutes(visitStart, normalizeStayDuration(to == null ? null : to.getStayDuration()));
        return visitStart <= close && visitEnd <= endMinute && visitEnd <= close;
    }

    /**
     * 根据 from、to 估算交通耗时、距离或费用，供路线时间表使用。
     */
    private TravelTimeService.TravelLegEstimate estimateLeg(Poi from, Poi to) {
        if (from == null || to == null || from.getLatitude() == null || from.getLongitude() == null
                || to.getLatitude() == null || to.getLongitude() == null) {
            return new TravelTimeService.TravelLegEstimate(0, BigDecimal.ZERO, "待选择");
        }
        return travelTimeService.estimateTravelLeg(from, to);
    }

    /**
     * 根据 req 推导业务值，缺失时使用系统默认规则兜底。
     */
    public LocalDate resolveTripDate(GenerateReqDTO req) {
        if (req == null || !StringUtils.hasText(req.getTripDate())) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(req.getTripDate());
        } catch (DateTimeParseException ex) {
            return LocalDate.now();
        }
    }

    /**
     * 解析 timeStr、defaultMinutes，转换成后续计算需要的结构化数据。
     */
    public int parseTimeMinutes(String timeStr, int defaultMinutes) {
        if (!StringUtils.hasText(timeStr) || !timeStr.contains(":")) {
            return defaultMinutes;
        }
        try {
            String[] parts = timeStr.split(":");
            if (parts.length < 2) {
                return defaultMinutes;
            }
            int hours = Integer.parseInt(parts[0].trim());
            int minutes = Integer.parseInt(parts[1].trim());
            if (hours < 0 || minutes < 0 || minutes > 59) {
                return defaultMinutes;
            }
            return hours * 60 + minutes;
        } catch (RuntimeException ex) {
            return defaultMinutes;
        }
    }

    /**
     * 根据 poi、defaultMinute 推导业务值，缺失时使用系统默认规则兜底。
     */
    public int resolveOpenMinute(Poi poi, int defaultMinute) {
        if (poi == null || poi.getOpenTime() == null) {
            return defaultMinute;
        }
        LocalTime openTime = poi.getOpenTime();
        return openTime.getHour() * 60 + openTime.getMinute();
    }

    /**
     * 根据 poi、defaultMinute 推导业务值，缺失时使用系统默认规则兜底。
     */
    public int resolveCloseMinute(Poi poi, int defaultMinute) {
        if (poi == null || poi.getCloseTime() == null) {
            return defaultMinute;
        }
        LocalTime closeTime = poi.getCloseTime();
        return closeTime.getHour() * 60 + closeTime.getMinute();
    }

    /**
     * 根据 poi 推导业务值，缺失时使用系统默认规则兜底。
     */
    public int resolveStayMinutes(Poi poi) {
        return normalizeStayDuration(poi == null ? null : poi.getStayDuration());
    }

    /**
     * 根据 poi 推导业务值，缺失时使用系统默认规则兜底。
     */
    public BigDecimal resolveCost(Poi poi) {
        return poi == null || poi.getAvgCost() == null ? BigDecimal.ZERO : poi.getAvgCost();
    }

    /**
     * 把当天分钟数格式化成 HH:mm，写入行程节点开始和结束时间。
     */
    public String formatTime(int minutes) {
        int normalized = Math.floorMod(minutes, 24 * 60);
        return String.format("%02d:%02d", normalized / 60, normalized % 60);
    }

    /**
     * 根据 req 组装下游需要的对象、查询条件或展示文案。
     */
    public Poi buildDeparturePoi(GenerateReqDTO req) {
        if (req == null || req.getDepartureLatitude() == null || req.getDepartureLongitude() == null) {
            return null;
        }
        Poi poi = new Poi();
        poi.setId(-1L);
        poi.setName("当前位置");
        poi.setCityName(req.getCityName());
        poi.setCityCode(req.getCityCode());
        poi.setLatitude(BigDecimal.valueOf(req.getDepartureLatitude()));
        poi.setLongitude(BigDecimal.valueOf(req.getDepartureLongitude()));
        poi.setSourceType("departure");
        return poi;
    }

    /**
     * 规范化 stayDuration，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private int normalizeStayDuration(Integer stayDuration) {
        if (stayDuration == null || stayDuration <= 0) {
            return 90;
        }
        return stayDuration;
    }

    /**
     * 根据 poi 计算 POI 或路线评分，供候选排序使用。
     */
    private double scoreOf(Poi poi) {
        if (poi == null) {
            return 0D;
        }
        return poi.getTempScore() == null ? scoringStrategy.scorePoi(null, poi) : poi.getTempScore();
    }

    /**
     * 计算两个 POI 的直线距离，作为最近下一站选择和交通估算输入。
     */
    private double distanceKm(Poi from, Poi to) {
        if (from == null || to == null || from.getLatitude() == null || from.getLongitude() == null
                || to.getLatitude() == null || to.getLongitude() == null) {
            return Double.MAX_VALUE / 4D;
        }
        double lat1 = Math.toRadians(from.getLatitude().doubleValue());
        double lat2 = Math.toRadians(to.getLatitude().doubleValue());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(to.getLongitude().doubleValue() - from.getLongitude().doubleValue());
        double a = Math.sin(dLat / 2D) * Math.sin(dLat / 2D)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2D) * Math.sin(dLon / 2D);
        return 6371.0088D * 2D * Math.atan2(Math.sqrt(a), Math.sqrt(1D - a));
    }

    /**
     * 判断 poi、mustVisitKeywords 是否满足当前业务匹配条件。
     */
    private boolean matchesAnyMustVisit(Poi poi, List<String> mustVisitKeywords) {
        return mustVisitKeywords != null && mustVisitKeywords.stream().anyMatch(keyword -> matchesMustVisit(poi, keyword));
    }

    /**
     * 判断 poi、mustVisitKeywords、coveredMustVisit 是否满足当前业务匹配条件。
     */
    private boolean matchesUncoveredMustVisit(Poi poi, List<String> mustVisitKeywords, Set<String> coveredMustVisit) {
        if (mustVisitKeywords == null) {
            return false;
        }
        for (String keyword : mustVisitKeywords) {
            if ((coveredMustVisit == null || !coveredMustVisit.contains(keyword)) && matchesMustVisit(poi, keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 当 POI 命中必去关键词时，把对应关键词加入已覆盖集合。
     */
    private void markMustVisitCovered(Poi poi, List<String> mustVisitKeywords, Set<String> coveredMustVisit) {
        if (mustVisitKeywords == null || coveredMustVisit == null) {
            return;
        }
        for (String keyword : mustVisitKeywords) {
            if (matchesMustVisit(poi, keyword)) {
                coveredMustVisit.add(keyword);
            }
        }
    }

    /**
     * 判断 poi、keyword 是否满足当前业务匹配条件。
     */
    private boolean matchesMustVisit(Poi poi, String keyword) {
        if (poi == null || !StringUtils.hasText(keyword)) {
            return false;
        }
        String poiText = normalizeText(String.join(" ",
                nullToEmpty(poi.getName()),
                nullToEmpty(poi.getCategory()),
                nullToEmpty(poi.getTags()),
                nullToEmpty(poi.getDescription())));
        String normalizedKeyword = normalizeText(keyword);
        return StringUtils.hasText(poiText)
                && StringUtils.hasText(normalizedKeyword)
                && (poiText.contains(normalizedKeyword) || normalizedKeyword.contains(poiText));
    }

    /**
     * 规范化 value，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeText(String value) {
        return StringUtils.hasText(value)
                ? value.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s,，。！？!?:：；、\"'“”‘’()（）\\[\\]{}<>《》·`~_-]+", "")
                : "";
    }

    /**
     * 把 null 文本转为空字符串，简化后续关键词 contains 判断。
     */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /**
     * 根据 path 组装下游需要的对象、查询条件或展示文案。
     */
    private String buildSignature(List<Poi> path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        return path.stream()
                .map(poi -> poi == null || poi.getId() == null ? "x" : String.valueOf(poi.getId()))
                .collect(Collectors.joining("-"));
    }

    /**
     * 安全处理 left、right，避免空值或异常数据影响主流程。
     */
    private int safeAddMinutes(int left, int right) {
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
     * 路线候选结果，记录节点顺序、总成本、总时长、评分和不可达原因。
     */
    public record RouteOption(List<Poi> path, String signature, double utility) {
    }
}
