package com.citytrip.service.impl;

import com.citytrip.config.AmapProperties;
import com.citytrip.model.entity.Poi;
import com.citytrip.service.TravelTimeService;
import com.citytrip.service.TravelModeRequest;
import com.citytrip.service.geo.GeoPoint;
import com.citytrip.service.geo.GeoRouteEstimate;
import com.citytrip.service.geo.GeoRouteStep;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 高德交通耗时服务实现，按用户选择的交通方式调用高德路线 API，失败时回退本地估算。
 */
@Service
public class AmapTravelTimeServiceImpl implements TravelTimeService {

    private static final Logger log = LoggerFactory.getLogger(AmapTravelTimeServiceImpl.class);
    private static final BigDecimal METERS_PER_KM = BigDecimal.valueOf(1000L);

    private final AmapProperties amapProperties;
    private final RestTemplate amapRestTemplate;
    private final ObjectMapper objectMapper;
    private final LocalTravelTimeServiceImpl localTravelTimeService;

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    @Autowired
    public AmapTravelTimeServiceImpl(AmapProperties amapProperties,
                                     @Qualifier("amapRestTemplate") RestTemplate amapRestTemplate,
                                     ObjectMapper objectMapper,
                                     LocalTravelTimeServiceImpl localTravelTimeService) {
        this.amapProperties = amapProperties;
        this.amapRestTemplate = amapRestTemplate;
        this.objectMapper = objectMapper;
        this.localTravelTimeService = localTravelTimeService;
    }

    /**
     * 根据 from、to 估算交通耗时、距离或费用，供路线时间表使用。
     */
    @Override
    public int estimateTravelTimeMinutes(Poi from, Poi to) {
        return estimateTravelLeg(from, to).estimatedMinutes();
    }

    /**
     * 根据 from、to、requestedMode 估算交通耗时、距离或费用，供路线时间表使用。
     */
    @Override
    public TravelLegEstimate estimateTravelLeg(Poi from, Poi to, TravelModeRequest requestedMode) {
        TravelModeRequest effectiveMode = requestedMode == null ? TravelModeRequest.AUTO : requestedMode;
        if (effectiveMode.isAuto()) {
            return localTravelTimeService.estimateTravelLeg(from, to);
        }
        if (from == null || to == null || samePoi(from, to)) {
            return localTravelTimeService.estimateTravelLeg(from, to);
        }
        if (!isReady() || !hasCoordinate(from) || !hasCoordinate(to)) {
            return localTravelTimeService.estimateTravelLeg(from, to);
        }

        try {
            return queryRequestedMode(from, to, effectiveMode)
                    .filter(estimate -> estimate.estimatedMinutes() > 0)
                    .orElseGet(() -> localTravelTimeService.estimateTravelLeg(from, to));
        } catch (RestClientException ex) {
            log.warn("Amap explicit route request failed, fallback to local estimator. mode={}, from={}, to={}, reason={}",
                    effectiveMode.code(), safeName(from), safeName(to), ex.getMessage());
            return localTravelTimeService.estimateTravelLeg(from, to);
        } catch (Exception ex) {
            log.warn("Amap explicit route parsing failed, fallback to local estimator. mode={}, from={}, to={}, reason={}",
                    effectiveMode.code(), safeName(from), safeName(to), ex.getMessage());
            return localTravelTimeService.estimateTravelLeg(from, to);
        }
    }

    /**
     * 根据 from、to 估算交通耗时、距离或费用，供路线时间表使用。
     */
    @Override
    public TravelLegEstimate estimateTravelLeg(Poi from, Poi to) {
        return localTravelTimeService.estimateTravelLeg(from, to);
    }

    /**
     * 根据用户选择的出行方式选择高德步行、骑行、公交或驾车接口。
     */
    private Optional<TravelLegEstimate> queryRequestedMode(Poi from, Poi to, TravelModeRequest requestedMode) {
        return switch (requestedMode) {
            case AUTO -> Optional.empty();
            case WALK -> queryRoute(AmapMode.WALKING, from, to);
            case BIKE -> queryRoute(AmapMode.BICYCLING, from, to);
            case TRANSIT -> queryRoute(AmapMode.TRANSIT, from, to);
            case TAXI -> queryRoute(AmapMode.DRIVING, from, to);
        };
    }

    /**
     * 检查高德配置是否启用且具备 API Key，未就绪时走本地估算。
     */
    private boolean isReady() {
        return amapProperties != null
                && amapProperties.isEnabled()
                && StringUtils.hasText(amapProperties.getBaseUrl())
                && StringUtils.hasText(amapProperties.getApiKey());
    }

    /**
     * 向高德路线接口发起请求，并把 JSON 响应解析为统一交通估算对象。
     */
    private Optional<TravelLegEstimate> queryRoute(AmapMode mode, Poi from, Poi to) {
        MultiValueMap<String, String> query = buildBaseQuery(from, to);
        String path = switch (mode) {
            case WALKING -> amapProperties.getWalkingPath();
            case BICYCLING -> amapProperties.getBicyclingPath();
            case TRANSIT -> {
                query.add("city", resolveCityName(from, to));
                query.add("cityd", resolveCityName(to, from));
                yield amapProperties.getTransitPath();
            }
            case DRIVING -> amapProperties.getDrivingPath();
        };
        addSignatureIfNecessary(query);
        JsonNode root = callJson(path, query);
        if (mode == AmapMode.BICYCLING) {
            if (root.path("errcode").asInt(-1) != 0) {
                String errCode = root.path("errcode").asText("");
                String errMsg = root.path("errmsg").asText("");
                log.warn("Amap route returned non-success bicycling response. mode={}, errcode={}, errmsg={}",
                        mode.configName, errCode, errMsg);
                return Optional.empty();
            }
        } else if (!"1".equals(root.path("status").asText())) {
            String infoCode = root.path("infocode").asText("");
            String info = root.path("info").asText("");
            log.warn("Amap route returned non-success status. mode={}, infocode={}, info={}", mode.configName, infoCode, info);
            return Optional.empty();
        }
        return parseEstimate(mode, root);
    }

    /**
     * 把起终点 POI 坐标转换成高德接口需要的 origin 和 destination 参数。
     */
    private MultiValueMap<String, String> buildBaseQuery(Poi from, Poi to) {
        MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        query.add("origin", formatLocation(from));
        query.add("destination", formatLocation(to));
        query.add("key", amapProperties.getApiKey().trim());
        return query;
    }

    /**
     * 开启高德签名时，对当前 query 参数生成 sig 并追加到请求参数中。
     */
    private void addSignatureIfNecessary(MultiValueMap<String, String> query) {
        if (amapProperties.isSignRequests() && StringUtils.hasText(amapProperties.getSecurityKey())) {
            query.add("sig", sign(query));
        }
    }

    /**
     * 执行高德 GET 请求并解析 JSON，响应为空或解析失败时返回空对象供上层回退。
     */
    private JsonNode callJson(String path, MultiValueMap<String, String> query) {
        URI uri = buildUri(path, query);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.USER_AGENT, "citytrip-backend/1.0");
        ResponseEntity<String> response = amapRestTemplate.exchange(uri, HttpMethod.GET, new HttpEntity<>(headers), String.class);
        String body = response.getBody();
        if (!StringUtils.hasText(body)) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            log.warn("Failed to parse Amap response json. uri={}, reason={}", uri, ex.getMessage());
            return objectMapper.createObjectNode();
        }
    }

    /**
     * 根据 path、query 组装下游需要的对象、查询条件或展示文案。
     */
    private URI buildUri(String path, MultiValueMap<String, String> query) {
        String baseUrl = amapProperties.getBaseUrl().trim();
        String resolvedPath = StringUtils.hasText(path) ? path.trim() : "";
        String url;
        if (resolvedPath.toLowerCase(Locale.ROOT).startsWith("http://")
                || resolvedPath.toLowerCase(Locale.ROOT).startsWith("https://")) {
            url = resolvedPath;
        } else if (baseUrl.endsWith("/") && resolvedPath.startsWith("/")) {
            url = baseUrl + resolvedPath.substring(1);
        } else if (!baseUrl.endsWith("/") && !resolvedPath.startsWith("/")) {
            url = baseUrl + "/" + resolvedPath;
        } else {
            url = baseUrl + resolvedPath;
        }
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url);
        query.forEach((key, values) -> values.forEach(value -> builder.queryParam(key, value)));
        return builder.build().encode().toUri();
    }

    /**
     * 根据接口类型把高德 JSON 解析为统一交通估算对象。
     */
    private Optional<TravelLegEstimate> parseEstimate(AmapMode mode, JsonNode root) {
        return switch (mode) {
            case WALKING, DRIVING -> parsePathEstimate(mode, root.path("route").path("paths").path(0));
            case BICYCLING -> parsePathEstimate(mode, root.path("data").path("paths").path(0));
            case TRANSIT -> parseTransitEstimate(root.path("route").path("transits").path(0));
        };
    }

    /**
     * 解析 mode、path，转换成后续计算需要的结构化数据。
     */
    private Optional<TravelLegEstimate> parsePathEstimate(AmapMode mode, JsonNode path) {
        if (path.isMissingNode() || path.isNull()) {
            return Optional.empty();
        }
        Integer seconds = parsePositiveInt(path.path("duration"));
        Integer distanceMeters = parsePositiveInt(path.path("distance"));
        if (seconds == null || seconds <= 0) {
            return Optional.empty();
        }
        List<GeoPoint> points = new ArrayList<>();
        List<GeoRouteStep> routeSteps = new ArrayList<>();
        JsonNode steps = path.path("steps");
        if (steps.isArray()) {
            for (JsonNode step : steps) {
                List<GeoPoint> stepPoints = parsePolyline(step.path("polyline").asText(""));
                points.addAll(stepPoints);
                routeSteps.add(new GeoRouteStep(
                        normalizeText(step.path("instruction").asText("")),
                        stepTypeFor(mode),
                        parsePositiveInt(step.path("distance")),
                        secondsToMinutes(parsePositiveInt(step.path("duration"))),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        stepPoints
                ));
            }
        }
        BigDecimal distanceKm = distanceMeters == null ? null : metersToKm(distanceMeters);
        GeoRouteEstimate detailed = new GeoRouteEstimate(toMinutes(seconds), distanceKm, mode.label, points, routeSteps);
        return Optional.of(new TravelLegEstimate(toMinutes(seconds), distanceKm, mode.label, points, detailed));
    }

    /**
     * 把高德路线模式转换为前端导航步骤类型，例如 walk、bike、taxi 或 transit。
     */
    private String stepTypeFor(AmapMode mode) {
        return switch (mode) {
            case WALKING -> "walk";
            case BICYCLING -> "bike";
            case DRIVING -> "taxi";
            case TRANSIT -> "transit";
        };
    }

    /**
     * 解析 transit，转换成后续计算需要的结构化数据。
     */
    private Optional<TravelLegEstimate> parseTransitEstimate(JsonNode transit) {
        if (transit.isMissingNode() || transit.isNull()) {
            return Optional.empty();
        }
        Integer seconds = parsePositiveInt(transit.path("duration"));
        if (seconds == null || seconds <= 0) {
            return Optional.empty();
        }
        Integer routeDistanceMeters = parsePositiveInt(transit.path("distance"));
        int segmentDistanceMeters = 0;
        List<GeoPoint> points = new ArrayList<>();
        List<GeoRouteStep> routeSteps = new ArrayList<>();
        JsonNode segments = transit.path("segments");
        if (segments.isArray()) {
            for (JsonNode segment : segments) {
                segmentDistanceMeters += parseSegmentDistance(segment);
                points.addAll(parseTransitSegmentPolyline(segment));
                routeSteps.addAll(parseTransitSegmentSteps(segment));
            }
        }
        int distanceMeters = routeDistanceMeters != null && routeDistanceMeters > 0
                ? routeDistanceMeters
                : segmentDistanceMeters;
        BigDecimal distanceKm = distanceMeters <= 0 ? null : metersToKm(distanceMeters);
        GeoRouteEstimate detailed = new GeoRouteEstimate(toMinutes(seconds), distanceKm, AmapMode.TRANSIT.label, points, routeSteps);
        return Optional.of(new TravelLegEstimate(toMinutes(seconds), distanceKm, AmapMode.TRANSIT.label, points, detailed));
    }

    /**
     * 解析 segment，转换成后续计算需要的结构化数据。
     */
    private int parseSegmentDistance(JsonNode segment) {
        int meters = 0;
        Integer walking = parsePositiveInt(segment.path("walking").path("distance"));
        if (walking != null) {
            meters += walking;
        }
        JsonNode buslines = segment.path("bus").path("buslines");
        if (buslines.isArray()) {
            for (JsonNode busline : buslines) {
                Integer distance = parsePositiveInt(busline.path("distance"));
                if (distance != null) {
                    meters += distance;
                }
            }
        }
        return meters;
    }

    /**
     * 解析 segment，转换成后续计算需要的结构化数据。
     */
    private List<GeoPoint> parseTransitSegmentPolyline(JsonNode segment) {
        List<GeoPoint> points = new ArrayList<>();
        JsonNode walkingSteps = segment.path("walking").path("steps");
        if (walkingSteps.isArray()) {
            for (JsonNode step : walkingSteps) {
                points.addAll(parsePolyline(step.path("polyline").asText("")));
            }
        }
        JsonNode buslines = segment.path("bus").path("buslines");
        if (buslines.isArray()) {
            for (JsonNode busline : buslines) {
                points.addAll(parsePolyline(busline.path("polyline").asText("")));
            }
        }
        return dedupeConsecutive(points);
    }

    /**
     * 解析 segment，转换成后续计算需要的结构化数据。
     */
    private List<GeoRouteStep> parseTransitSegmentSteps(JsonNode segment) {
        List<GeoRouteStep> steps = new ArrayList<>();
        JsonNode walkingSteps = segment.path("walking").path("steps");
        if (walkingSteps.isArray()) {
            for (JsonNode step : walkingSteps) {
                List<GeoPoint> stepPoints = parsePolyline(step.path("polyline").asText(""));
                steps.add(new GeoRouteStep(
                        normalizeText(step.path("instruction").asText("")),
                        "walk",
                        parsePositiveInt(step.path("distance")),
                        secondsToMinutes(parsePositiveInt(step.path("duration"))),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        stepPoints
                ));
            }
        }
        JsonNode buslines = segment.path("bus").path("buslines");
        if (buslines.isArray()) {
            for (JsonNode busline : buslines) {
                List<GeoPoint> busPoints = parsePolyline(busline.path("polyline").asText(""));
                steps.add(new GeoRouteStep(
                        normalizeText(busline.path("name").asText("")),
                        "bus",
                        parsePositiveInt(busline.path("distance")),
                        secondsToMinutes(parsePositiveInt(busline.path("duration"))),
                        normalizeText(busline.path("name").asText("")),
                        normalizeText(busline.path("departure_stop").path("name").asText("")),
                        normalizeText(busline.path("arrival_stop").path("name").asText("")),
                        null,
                        null,
                        parsePositiveInt(busline.path("via_num")),
                        busPoints
                ));
            }
        }
        return steps;
    }

    /**
     * 解析 polyline，转换成后续计算需要的结构化数据。
     */
    private List<GeoPoint> parsePolyline(String polyline) {
        if (!StringUtils.hasText(polyline)) {
            return List.of();
        }
        List<GeoPoint> points = new ArrayList<>();
        for (String pair : polyline.split(";")) {
            if (!StringUtils.hasText(pair) || !pair.contains(",")) {
                continue;
            }
            String[] parts = pair.split(",", 2);
            try {
                BigDecimal lng = new BigDecimal(parts[0].trim());
                BigDecimal lat = new BigDecimal(parts[1].trim());
                GeoPoint point = new GeoPoint(lat, lng);
                if (point.valid()) {
                    points.add(point);
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed points from provider payloads.
            }
        }
        return dedupeConsecutive(points);
    }

    /**
     * 去除连续重复坐标点，减少前端地图折线冗余。
     */
    private List<GeoPoint> dedupeConsecutive(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) {
            return List.of();
        }
        List<GeoPoint> deduped = new ArrayList<>();
        GeoPoint previous = null;
        for (GeoPoint point : points) {
            if (point == null || !point.valid()) {
                continue;
            }
            if (previous == null
                    || previous.latitude().compareTo(point.latitude()) != 0
                    || previous.longitude().compareTo(point.longitude()) != 0) {
                deduped.add(point);
                previous = point;
            }
        }
        return deduped;
    }

    /**
     * 解析 node，转换成后续计算需要的结构化数据。
     */
    private Integer parsePositiveInt(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return Math.max(0, node.asInt());
        }
        String text = node.asText("");
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return Math.max(0, new BigDecimal(text.trim()).setScale(0, RoundingMode.HALF_UP).intValue());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * 把高德返回的米转换为公里，并保留一位小数用于展示。
     */
    private BigDecimal metersToKm(int meters) {
        return BigDecimal.valueOf(Math.max(0, meters))
                .divide(METERS_PER_KM, 1, RoundingMode.HALF_UP);
    }

    /**
     * 把 seconds 转换成 Controller 或前端需要的返回对象。
     */
    private int toMinutes(int seconds) {
        return Math.max(1, (int) Math.ceil(Math.max(0, seconds) / 60.0D));
    }

    /**
     * 把高德步骤秒数转换为分钟数，空值保持为空。
     */
    private Integer secondsToMinutes(Integer seconds) {
        return seconds == null ? null : toMinutes(seconds);
    }

    /**
     * 规范化 value，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /**
     * 把 POI 经纬度格式化为高德要求的“经度,纬度”请求参数。
     */
    private String formatLocation(Poi poi) {
        return poi.getLongitude().setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                + ","
                + poi.getLatitude().setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /**
     * 根据 primary、secondary 推导业务值，缺失时使用系统默认规则兜底。
     */
    private String resolveCityName(Poi primary, Poi secondary) {
        if (primary != null && StringUtils.hasText(primary.getCityName())) {
            return primary.getCityName().trim();
        }
        if (secondary != null && StringUtils.hasText(secondary.getCityName())) {
            return secondary.getCityName().trim();
        }
        return StringUtils.hasText(amapProperties.getDefaultCityName())
                ? amapProperties.getDefaultCityName().trim()
                : "鎴愰兘";
    }

    /**
     * 通过 POI ID 判断起点和终点是否为同一地点，同点时跳过高德请求。
     */
    private boolean samePoi(Poi from, Poi to) {
        return from.getId() != null && Objects.equals(from.getId(), to.getId());
    }

    /**
     * 根据 poi 判断目标数据是否具备所需状态或字段。
     */
    private boolean hasCoordinate(Poi poi) {
        return poi != null
                && poi.getLatitude() != null
                && poi.getLongitude() != null
                && Math.abs(poi.getLatitude().doubleValue()) <= 90D
                && Math.abs(poi.getLongitude().doubleValue()) <= 180D;
    }

    /**
     * 计算两个 POI 坐标的直线距离，用于本地兜底和距离判断。
     */
    private double straightDistanceKm(Poi from, Poi to) {
        if (!hasCoordinate(from) || !hasCoordinate(to)) {
            return Double.MAX_VALUE;
        }
        double lat1 = Math.toRadians(from.getLatitude().doubleValue());
        double lat2 = Math.toRadians(to.getLatitude().doubleValue());
        double deltaLat = lat1 - lat2;
        double deltaLon = Math.toRadians(from.getLongitude().doubleValue() - to.getLongitude().doubleValue());
        double a = Math.pow(Math.sin(deltaLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(deltaLon / 2), 2);
        return 2 * 6371.0D * Math.asin(Math.sqrt(a));
    }

    /**
     * 按高德规则排序 query 参数并拼接安全密钥，生成 MD5 sig。
     */
    private String sign(MultiValueMap<String, String> query) {
        TreeMap<String, String> sorted = new TreeMap<>();
        query.forEach((key, values) -> {
            if (!"sig".equals(key) && values != null && !values.isEmpty()) {
                sorted.put(key, values.get(0));
            }
        });
        StringBuilder raw = new StringBuilder();
        sorted.forEach((key, value) -> raw.append(key).append('=').append(value));
        raw.append(amapProperties.getSecurityKey().trim());
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(md5.digest(raw.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign Amap request", ex);
        }
    }

    /**
     * 安全处理 poi，避免空值或异常数据影响主流程。
     */
    private String safeName(Poi poi) {
        return poi == null ? null : poi.getName();
    }

    /**
     * AmapMode 组件，承担当前包下对应的业务职责。
     */
    private enum AmapMode {
        WALKING("walking", "\u6B65\u884C"),
        BICYCLING("bicycling", "\u9A91\u884C"),
        TRANSIT("transit", "\u516C\u4EA4+\u6B65\u884C"),
        DRIVING("driving", "\u6253\u8F66");

        private final String configName;
        private final String label;

        /**
         * 接收 configName、label 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
         */
        AmapMode(String configName, String label) {
            this.configName = configName;
            this.label = label;
        }
    }
}

