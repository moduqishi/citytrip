package com.citytrip.service.impl;

import com.citytrip.mapper.PoiMapper;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.domain.policy.MaxStopsPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 路线规划编排器，按请求规范化、候选召回、必去点补偿、路线搜索和失败诊断生成结果。
 */
@Component
public class PlanningOrchestrator {

    public static final String ALGORITHM_VERSION = "constraint-aware-hybrid-v3";
    public static final String RECALL_STRATEGY = "hybrid-usercf-content-v1";

    private static final Logger log = LoggerFactory.getLogger(PlanningOrchestrator.class);
    private static final int PLANNING_DB_FETCH_LIMIT = 200;
    private static final int RECALL_LIMIT = 18;
    private static final int EXTERNAL_RECALL_LIMIT = 8;
    private static final int MAX_RECALL_POOL_SIZE = RECALL_LIMIT + EXTERNAL_RECALL_LIMIT;
    private static final Pattern ASCII_TOKEN_PATTERN = Pattern.compile("[a-z0-9]{2,}");
    private final PoiMapper poiMapper;
    private final ItineraryRouteOptimizer routeOptimizer;
    private final Executor planningExecutor;
    private final MaxStopsPolicy maxStopsPolicy;

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    public PlanningOrchestrator(PoiMapper poiMapper,
                                ItineraryRouteOptimizer routeOptimizer,
                                MaxStopsPolicy maxStopsPolicy,
                                @Qualifier("itineraryPlanningExecutor") Executor planningExecutor) {
        this.poiMapper = poiMapper;
        this.routeOptimizer = routeOptimizer;
        this.maxStopsPolicy = maxStopsPolicy;
        this.planningExecutor = planningExecutor;
    }

    /**
     * 接收用户 ID、规划请求和 VO 构建器，完成规范化、召回、路线搜索和失败诊断。
     */
    public PlanningResult generate(Long userId,
                                   GenerateReqDTO request,
                                   RouteItineraryBuilder itineraryBuilder) {
        LocalDateTime planningStartedAt = LocalDateTime.now();
        GenerateReqDTO normalized = routeOptimizer.normalizeRequest(request);

        CompletableFuture<RecallStage> recallFuture = CompletableFuture.supplyAsync(
                () -> safeRecallStage(userId, normalized),
                planningExecutor
        );
        CompletableFuture<RoutePlanningSnapshot> routeFuture = recallFuture.thenApplyAsync(
                stage -> routePlanningSnapshot(stage, normalized),
                planningExecutor
        );
        CompletableFuture<ItineraryVO> itineraryFuture = routeFuture.thenApplyAsync(
                itineraryBuilder::build,
                planningExecutor
        );

        return routeFuture.thenCombine(itineraryFuture, (snapshot, itinerary) -> {
            boolean success = itinerary != null && itinerary.getNodes() != null && !itinerary.getNodes().isEmpty();
            String failReason = success ? null : resolveFailReason(snapshot);
            return new PlanningResult(
                    snapshot.normalizedRequest(),
                    itinerary,
                    snapshot.rawCandidateCount(),
                    snapshot.filteredCandidateCount(),
                    snapshot.finalCandidateCount(),
                    snapshot.maxStops(),
                    snapshot.generatedRouteCount(),
                    itinerary == null || itinerary.getNodes() == null ? 0 : itinerary.getNodes().size(),
                    ALGORITHM_VERSION,
                    snapshot.recallStrategy(),
                    success,
                    failReason,
                    planningStartedAt
            );
        }).join();
    }

    /**
     * 按当前召回阶段查询一批候选 POI，并记录策略名称和候选数量。
     */
    private RecallStage recallStage(Long userId, GenerateReqDTO normalized) {
        List<Poi> rawCandidates = poiMapper.selectPlanningCandidates(
                normalized != null && Boolean.TRUE.equals(normalized.getIsRainy()),
                normalized == null ? null : normalized.getWalkingLevel(),
                normalized == null ? null : normalized.getCityCode(),
                normalized == null ? null : normalized.getCityName(),
                PLANNING_DB_FETCH_LIMIT
        );
        List<Poi> mergedCandidates = routeOptimizer.prepareCandidates(rawCandidates, normalized, false);
        if (mergedCandidates == null) {
            mergedCandidates = rawCandidates;
        }
        return new RecallStage(
                rawCandidates == null ? Collections.emptyList() : rawCandidates,
                rawCandidates,
                mergedCandidates,
                RECALL_STRATEGY
        );
    }

    /**
     * 安全处理 userId、normalized，避免空值或异常数据影响主流程。
     */
    private RecallStage safeRecallStage(Long userId, GenerateReqDTO normalized) {
        try {
            return recallStage(userId, normalized);
        } catch (Exception ex) {
            log.warn("Planning recall stage fallback to empty candidates, reason={}", ex.getMessage(), ex);
            return new RecallStage(
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    RECALL_STRATEGY + "-degraded"
            );
        }
    }



    /**
     * 合并严格召回、放宽召回和外部候选，按 POI ID 或名称坐标去重。
     */
    private List<Poi> mergeRecalledCandidates(List<Poi> recalledCandidates, List<Poi> externalCandidates) {
        if ((recalledCandidates == null || recalledCandidates.isEmpty())
                && (externalCandidates == null || externalCandidates.isEmpty())) {
            return Collections.emptyList();
        }
        List<Poi> merged = new ArrayList<>();
        Set<String> dedupeKeys = new LinkedHashSet<>();

        appendCandidates(merged, dedupeKeys, recalledCandidates);
        appendCandidates(merged, dedupeKeys, externalCandidates);

        if (merged.size() > MAX_RECALL_POOL_SIZE) {
            return new ArrayList<>(merged.subList(0, MAX_RECALL_POOL_SIZE));
        }
        return merged;
    }

    /**
     * 把召回候选追加到合并列表，并使用去重 Key 避免重复 POI。
     */
    private void appendCandidates(List<Poi> merged, Set<String> dedupeKeys, List<Poi> candidates) {
        if (merged == null || dedupeKeys == null || candidates == null || candidates.isEmpty()) {
            return;
        }
        for (Poi candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            String key = buildCandidateDedupeKey(candidate);
            if (dedupeKeys.add(key)) {
                merged.add(candidate);
            }
        }
    }

    /**
     * 根据 poi 组装下游需要的对象、查询条件或展示文案。
     */
    private String buildCandidateDedupeKey(Poi poi) {
        if (poi == null) {
            return "null";
        }
        if (poi.getId() != null) {
            return "id:" + poi.getId();
        }
        String name = StringUtils.hasText(poi.getName()) ? poi.getName().trim().toLowerCase(Locale.ROOT) : "";
        String lat = poi.getLatitude() == null ? "" : poi.getLatitude().toPlainString();
        String lon = poi.getLongitude() == null ? "" : poi.getLongitude().toPlainString();
        return name + "|" + lat + "|" + lon;
    }

    /**
     * 整理本次规划请求、候选池、召回阶段和路线候选，供日志和失败诊断使用。
     */
    private RoutePlanningSnapshot routePlanningSnapshot(RecallStage recallStage, GenerateReqDTO normalized) {
        List<Poi> candidates = recallStage.recalledCandidates() == null ? Collections.emptyList() : recallStage.recalledCandidates();
        candidates = mergeWithMustVisitCandidates(candidates, recallStage.filteredCandidates(), normalized);
        int maxStops = maxStopsPolicy.resolve(normalized, candidates.size());
        int tripDayCount = resolveTripDayCount(normalized);
        List<ItineraryRouteOptimizer.RouteOption> rankedRoutes = tripDayCount > 1
                ? rankMultiDayRoutes(candidates, normalized, maxStops, tripDayCount)
                : routeOptimizer.rankRoutes(candidates, normalized, maxStops);
        String failureReason = rankedRoutes == null || rankedRoutes.isEmpty()
                ? diagnosePlanningFailure(candidates, normalized, maxStops, tripDayCount)
                : null;
        return new RoutePlanningSnapshot(
                normalized,
                recallStage.rawCandidates().size(),
                recallStage.filteredCandidates().size(),
                candidates.size(),
                maxStops,
                rankedRoutes == null ? Collections.emptyList() : rankedRoutes,
                recallStage.recallStrategy(),
                failureReason
        );
    }

    /**
     * 按行程天数分配候选 POI，逐日调用路线优化器生成多日路线。
     */
    private List<ItineraryRouteOptimizer.RouteOption> rankMultiDayRoutes(List<Poi> candidates,
                                                                          GenerateReqDTO normalized,
                                                                          int maxStops,
                                                                          int tripDayCount) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<Poi> remaining = new ArrayList<>(candidates);
        List<Poi> mergedPath = new ArrayList<>();
        List<String> daySignatures = new ArrayList<>();
        List<String> remainingMustVisit = new ArrayList<>(normalizeMustVisitKeywords(normalized));
        double totalUtility = 0D;

        for (int day = 0; day < tripDayCount; day++) {
            if (remaining.isEmpty()) {
                break;
            }
            int dailyMaxStops = resolveDailyMaxStops(maxStops, tripDayCount, remaining.size());
            if (dailyMaxStops <= 0) {
                break;
            }
            List<String> dayMustVisitKeywords = selectDailyMustVisitKeywords(remaining, remainingMustVisit, dailyMaxStops);
            GenerateReqDTO dayRequest = dayMustVisitKeywords.isEmpty()
                    ? normalized
                    : copyRequestWithMustVisit(normalized, dayMustVisitKeywords);
            List<ItineraryRouteOptimizer.RouteOption> dailyRanked = routeOptimizer.rankRoutes(remaining, dayRequest, dailyMaxStops);
            if (dailyRanked == null || dailyRanked.isEmpty() || dailyRanked.get(0) == null || dailyRanked.get(0).path().isEmpty()) {
                break;
            }

            ItineraryRouteOptimizer.RouteOption bestForDay = dailyRanked.get(0);
            mergedPath.addAll(bestForDay.path());
            daySignatures.add(bestForDay.signature());
            totalUtility += bestForDay.utility();
            remainingMustVisit.removeIf(keyword -> pathContainsKeyword(bestForDay.path(), keyword));

            Set<Long> usedPoiIds = bestForDay.path().stream()
                    .map(Poi::getId)
                    .collect(java.util.stream.Collectors.toSet());
            remaining.removeIf(poi -> poi != null && poi.getId() != null && usedPoiIds.contains(poi.getId()));
        }

        if (!remainingMustVisit.isEmpty()) {
            return Collections.emptyList();
        }
        if (mergedPath.isEmpty()) {
            return routeOptimizer.rankRoutes(candidates, normalized, maxStops);
        }
        String combinedSignature = String.join("|", daySignatures);
        return List.of(new ItineraryRouteOptimizer.RouteOption(mergedPath, combinedSignature, totalUtility));
    }

    /**
     * 根据 normalized 推导业务值，缺失时使用系统默认规则兜底。
     */
    private int resolveTripDayCount(GenerateReqDTO normalized) {
        if (normalized == null || normalized.getTripDays() == null) {
            return 1;
        }
        return Math.max(1, (int) Math.round(normalized.getTripDays()));
    }

    /**
     * 根据 maxStops、tripDayCount、remainingSize 推导业务值，缺失时使用系统默认规则兜底。
     */
    private int resolveDailyMaxStops(int maxStops, int tripDayCount, int remainingSize) {
        if (remainingSize <= 0 || maxStops <= 0) {
            return 0;
        }
        int average = (int) Math.ceil(maxStops * 1.0D / Math.max(tripDayCount, 1));
        int bounded = Math.max(1, average);
        return Math.min(bounded, remainingSize);
    }

    /**
     * 复制规划请求并替换必去点列表，用于按天拆分必去需求。
     */
    private GenerateReqDTO copyRequestWithMustVisit(GenerateReqDTO source, List<String> mustVisitKeywords) {
        if (source == null) {
            return null;
        }
        GenerateReqDTO copy = new GenerateReqDTO();
        copy.setCityName(source.getCityName());
        copy.setCityCode(source.getCityCode());
        copy.setTripDays(1.0D);
        copy.setTripDate(source.getTripDate());
        copy.setTotalBudget(source.getTotalBudget());
        copy.setBudgetLevel(source.getBudgetLevel());
        copy.setThemes(source.getThemes() == null ? List.of() : new ArrayList<>(source.getThemes()));
        copy.setIsRainy(source.getIsRainy());
        copy.setIsNight(source.getIsNight());
        copy.setWalkingLevel(source.getWalkingLevel());
        copy.setCompanionType(source.getCompanionType());
        copy.setStartTime(source.getStartTime());
        copy.setEndTime(source.getEndTime());
        copy.setMustVisitPoiNames(mustVisitKeywords == null ? List.of() : new ArrayList<>(mustVisitKeywords));
        // departurePlaceName field removed during refactor
        copy.setDepartureLatitude(source.getDepartureLatitude());
        copy.setDepartureLongitude(source.getDepartureLongitude());
        return copy;
    }

    /**
     * 从剩余必去关键词中挑选当天优先覆盖的部分，避免单日塞入过多 POI。
     */
    private List<String> selectDailyMustVisitKeywords(List<Poi> remainingCandidates,
                                                      List<String> remainingMustVisit,
                                                      int dailyMaxStops) {
        if (remainingMustVisit == null || remainingMustVisit.isEmpty() || dailyMaxStops <= 0) {
            return List.of();
        }
        List<String> selected = new ArrayList<>();
        for (String keyword : remainingMustVisit) {
            if (!StringUtils.hasText(keyword)) {
                continue;
            }
            if (matchesAnyMustVisitCandidate(remainingCandidates, keyword)) {
                selected.add(keyword);
            }
            if (selected.size() >= dailyMaxStops) {
                break;
            }
        }
        return selected;
    }

    /**
     * 规范化 recallStrategy，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeRecallStrategy(String recallStrategy) {
        return StringUtils.hasText(recallStrategy) ? recallStrategy.trim() : RECALL_STRATEGY;
    }

    /**
     * 根据 snapshot 推导业务值，缺失时使用系统默认规则兜底。
     */
    private String resolveFailReason(RoutePlanningSnapshot snapshot) {
        if (snapshot == null) {
            return "当前时间窗与约束条件下未找到可执行路线。";
        }
        if (StringUtils.hasText(snapshot.failureReason())) {
            return snapshot.failureReason();
        }
        return "当前时间窗与约束条件下未找到可执行路线。";
    }

    /**
     * 根据候选数量、预算和必去点覆盖情况生成前端可读的规划失败原因。
     */
    private String diagnosePlanningFailure(List<Poi> candidates,
                                           GenerateReqDTO request,
                                           int maxStops,
                                           int tripDayCount) {
        List<String> mustVisitKeywords = normalizeMustVisitKeywords(request);
        if (!mustVisitKeywords.isEmpty()) {
            List<String> missingInCandidates = mustVisitKeywords.stream()
                    .filter(keyword -> !matchesAnyMustVisitCandidate(candidates, keyword))
                    .toList();
            if (!missingInCandidates.isEmpty()) {
                return "以下必去点未召回到候选池：" + String.join("、", missingInCandidates) + "。";
            }
            if (tripDayCount <= 1 && mustVisitKeywords.size() > Math.max(0, maxStops)) {
                return "必去点数量超过单日可安排点位上限，请增加天数或减少必去点。";
            }
            if (request != null && request.getTotalBudget() != null) {
                double minRequiredBudget = estimateMinimumMustVisitCost(candidates, mustVisitKeywords);
                if (minRequiredBudget > request.getTotalBudget() + 1e-6) {
                    return "总预算不足以覆盖必去点，至少需要约 " + Math.round(minRequiredBudget) + " 元。";
                }
            }
            return "当前时间窗、营业时间或预算约束下，无法同时覆盖必去点：" + String.join("、", mustVisitKeywords) + "。";
        }
        if (request != null && request.getTotalBudget() != null) {
            return "当前预算与时间窗约束下未找到可执行路线，请适当提高预算或放宽时间安排。";
        }
        return "当前时间窗与约束条件下未找到可执行路线。";
    }

    /**
     * 判断 candidates、keyword 是否满足当前业务匹配条件。
     */
    private boolean matchesAnyMustVisitCandidate(List<Poi> candidates, String keyword) {
        if (!StringUtils.hasText(keyword) || candidates == null || candidates.isEmpty()) {
            return false;
        }
        MustVisitRequirement requirement = buildKeywordRequirement(keyword);
        return candidates.stream().anyMatch(poi -> matchesRequirement(poi, requirement));
    }

    /**
     * 判断已生成路线是否包含指定必去关键词。
     */
    private boolean pathContainsKeyword(List<Poi> path, String keyword) {
        if (!StringUtils.hasText(keyword) || path == null || path.isEmpty()) {
            return false;
        }
        MustVisitRequirement requirement = buildKeywordRequirement(keyword);
        return path.stream().anyMatch(poi -> matchesRequirement(poi, requirement));
    }

    /**
     * 根据 candidates、mustVisitKeywords 估算交通耗时、距离或费用，供路线时间表使用。
     */
    private double estimateMinimumMustVisitCost(List<Poi> candidates, List<String> mustVisitKeywords) {
        if (candidates == null || candidates.isEmpty() || mustVisitKeywords == null || mustVisitKeywords.isEmpty()) {
            return 0D;
        }
        double total = 0D;
        Set<Long> usedPoiIds = new LinkedHashSet<>();
        for (String keyword : mustVisitKeywords) {
            Poi cheapest = candidates.stream()
                    .filter(poi -> matchesMustVisit(poi, List.of(keyword)))
                    .filter(poi -> poi.getId() == null || !usedPoiIds.contains(poi.getId()))
                    .min((left, right) -> Double.compare(resolvePoiCost(left), resolvePoiCost(right)))
                    .orElse(null);
            if (cheapest == null) {
                continue;
            }
            if (cheapest.getId() != null) {
                usedPoiIds.add(cheapest.getId());
            }
            total += resolvePoiCost(cheapest);
        }
        return total;
    }

    /**
     * 根据 poi 推导业务值，缺失时使用系统默认规则兜底。
     */
    private double resolvePoiCost(Poi poi) {
        if (poi == null || poi.getAvgCost() == null) {
            return 0D;
        }
        return Math.max(0D, poi.getAvgCost().doubleValue());
    }

    /**
     * 把按必去关键词召回的 POI 合并进候选池，提高必去点命中率。
     */
    private List<Poi> mergeWithMustVisitCandidates(List<Poi> recalledCandidates,
                                                   List<Poi> filteredCandidates,
                                                   GenerateReqDTO normalizedRequest) {
        List<String> mustVisitKeywords = normalizeMustVisitKeywords(normalizedRequest);
        if (mustVisitKeywords.isEmpty()) {
            return recalledCandidates == null ? Collections.emptyList() : recalledCandidates;
        }

        List<Poi> merged = recalledCandidates == null ? new ArrayList<>() : new ArrayList<>(recalledCandidates);
        Set<Long> existingIds = new LinkedHashSet<>();
        for (Poi poi : merged) {
            if (poi != null && poi.getId() != null) {
                existingIds.add(poi.getId());
            }
        }

        if (filteredCandidates != null) {
            for (Poi poi : filteredCandidates) {
                if (!matchesMustVisit(poi, mustVisitKeywords)) {
                    continue;
                }
                Long poiId = poi.getId();
                if (poiId == null || existingIds.add(poiId)) {
                    merged.add(poi);
                }
            }
        }

        return merged;
    }

    /**
     * 规范化 request，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private List<String> normalizeMustVisitKeywords(GenerateReqDTO request) {
        return buildMustVisitRequirements(request).stream()
                .map(MustVisitRequirement::displayName)
                .toList();
    }

    /**
     * 根据 request 组装下游需要的对象、查询条件或展示文案。
     */
    private List<MustVisitRequirement> buildMustVisitRequirements(GenerateReqDTO request) {
        if (request == null || request.getMustVisitPoiNames() == null || request.getMustVisitPoiNames().isEmpty()) {
            return Collections.emptyList();
        }
        List<MustVisitRequirement> requirements = new ArrayList<>();
        for (String keyword : request.getMustVisitPoiNames()) {
            if (!StringUtils.hasText(keyword)) {
                continue;
            }
            requirements.add(buildKeywordRequirement(keyword));
        }
        return requirements.stream()
                .filter(requirement -> !requirement.variants().isEmpty())
                .toList();
    }

    /**
     * 判断 poi、mustVisitKeywords 是否满足当前业务匹配条件。
     */
    private boolean matchesMustVisit(Poi poi, List<String> mustVisitKeywords) {
        if (poi == null || !StringUtils.hasText(poi.getName()) || mustVisitKeywords == null || mustVisitKeywords.isEmpty()) {
            return false;
        }
        return mustVisitKeywords.stream()
                .filter(StringUtils::hasText)
                .map(this::buildKeywordRequirement)
                .filter(requirement -> !requirement.variants().isEmpty())
                .anyMatch(requirement -> matchesRequirement(poi, requirement));
    }

    /**
     * 根据 keyword 组装下游需要的对象、查询条件或展示文案。
     */
    private MustVisitRequirement buildKeywordRequirement(String keyword) {
        String displayName = keyword == null ? "" : keyword.trim();
        String comparable = normalizeComparableText(displayName);
        LinkedHashSet<String> variants = new LinkedHashSet<>();
        if (StringUtils.hasText(comparable)) {
            variants.add(comparable);
            extractAsciiTokens(comparable).forEach(variants::add);
        }
        return new MustVisitRequirement(displayName, variants);
    }

    /**
     * 判断 poi、requirement 是否满足当前业务匹配条件。
     */
    private boolean matchesRequirement(Poi poi, MustVisitRequirement requirement) {
        if (poi == null || requirement == null || !StringUtils.hasText(poi.getName())) {
            return false;
        }
        String poiComparable = normalizeComparableText(poi.getName());
        if (!StringUtils.hasText(poiComparable)) {
            return false;
        }
        return requirement.variants().stream()
                .filter(StringUtils::hasText)
                .anyMatch(variant -> poiComparable.contains(variant) || variant.contains(poiComparable));
    }

    /**
     * 规范化 raw，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeComparableText(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String lowered = raw.trim().toLowerCase(Locale.ROOT);
        return lowered.replaceAll("[\\s\\p{Punct}·•，。、“”‘’（）()【】\\-_/]+", "");
    }

    /**
     * 从必去关键词中提取英文和数字 token，用于英文名、拼音或编号匹配。
     */
    private List<String> extractAsciiTokens(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> tokens = new LinkedHashSet<>();
        Matcher matcher = ASCII_TOKEN_PATTERN.matcher(raw);
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return new ArrayList<>(tokens);
    }

    /**
     * 路线 VO 构建函数接口，PlanningOrchestrator 用它把 RouteOption 转换成 ItineraryVO。
     */
    @FunctionalInterface
    public interface RouteItineraryBuilder {
        /**
         * 根据 snapshot 组装下游需要的对象、查询条件或展示文案。
         */
        ItineraryVO build(RoutePlanningSnapshot snapshot);
    }

    /**
     * 一次路线规划的中间快照，记录请求、副本、候选池、召回阶段和生成出的路线候选。
     */
    public record RoutePlanningSnapshot(GenerateReqDTO normalizedRequest,
                                        int rawCandidateCount,
                                        int filteredCandidateCount,
                                        int finalCandidateCount,
                                        int maxStops,
                                        List<ItineraryRouteOptimizer.RouteOption> rankedRoutes,
                                        String recallStrategy,
                                        String failureReason) {

        /**
         * 私有构造器阻止工具类或常量类被实例化。
         */
        public int generatedRouteCount() {
            return rankedRoutes == null ? 0 : rankedRoutes.size();
        }
    }

    /**
     * 路线规划最终结果，包含主行程、备选行程、失败原因和调试快照。
     */
    public record PlanningResult(GenerateReqDTO normalizedRequest,
                                 ItineraryVO itinerary,
                                 int rawCandidateCount,
                                 int filteredCandidateCount,
                                 int finalCandidateCount,
                                 int maxStops,
                                 int generatedRouteCount,
                                 int displayedOptionCount,
                                 String algorithmVersion,
                                 String recallStrategy,
                                 boolean success,
                                 String failReason,
                                 LocalDateTime planningStartedAt) {
    }

    /**
     * 必去点匹配条件，保存用户输入关键词及可比较文本，用于判断候选 POI 是否覆盖必去需求。
     */
    private record MustVisitRequirement(String displayName, Set<String> variants) {
    }

    /**
     * 候选召回阶段枚举，记录严格召回、放宽条件和必去点补偿等规划路径。
     */
    private record RecallStage(List<Poi> rawCandidates,
                               List<Poi> filteredCandidates,
                               List<Poi> recalledCandidates,
                               String recallStrategy) {
    }
}
