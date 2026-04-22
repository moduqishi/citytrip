package com.citytrip.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.citytrip.mapper.PoiMapper;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.PoiSearchResultVO;
import com.citytrip.service.PoiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * POI 服务实现，读取本地 poi 表并补齐营业状态，也可调用高德关键字搜索返回临时 POI。
 */
@Service
public class PoiServiceImpl extends ServiceImpl<PoiMapper, Poi> implements PoiService {

    private static final int STALE_DAYS = 14;

    /**
     * 接收 POI 列表和游玩日期，逐个计算营业状态并写回非数据库展示字段。
     */
    @Override
    public List<Poi> enrichOperatingStatus(List<Poi> pois, LocalDate tripDate) {
        if (pois == null || pois.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDate effectiveDate = tripDate == null ? LocalDate.now() : tripDate;
        pois.forEach(poi -> applyOperatingStatus(poi, effectiveDate));
        return pois;
    }

    /**
     * 接收关键词和城市，调用高德 Place 搜索并转换成 PoiSearchResultVO。
     */
    @Override
    public List<PoiSearchResultVO> searchLive(String keyword, String city, int limit) {
        if (!StringUtils.hasText(keyword)) {
            return Collections.emptyList();
        }
        String normalizedKeyword = keyword.trim();
        String normalizedCity = StringUtils.hasText(city) ? city.trim() : null;
        int boundedLimit = Math.max(1, Math.min(limit <= 0 ? 8 : limit, 20));

        return baseMapper.searchByNameInCity(normalizedKeyword, null, normalizedCity, boundedLimit).stream()
                .map(this::toSearchResult)
                .limit(boundedLimit)
                .toList();
    }

    /**
     * 根据 POI 的临时关闭、闭馆星期和游玩日期，写入 operatingStatus、statusNote 等展示字段。
     */
    private void applyOperatingStatus(Poi poi, LocalDate tripDate) {
        boolean stale = isStatusStale(poi.getStatusUpdatedAt());
        boolean temporarilyClosed = Integer.valueOf(1).equals(poi.getTemporarilyClosed());
        boolean closedByWeekday = parseClosedWeekdays(poi.getClosedWeekdays()).contains(tripDate.getDayOfWeek());
        boolean missingBusinessHours = poi.getOpenTime() == null || poi.getCloseTime() == null;

        poi.setStatusStale(stale);
        poi.setAvailableOnTripDate(Boolean.TRUE);
        poi.setOperatingStatus("OPEN");
        poi.setAvailabilityNote(trimToNull(poi.getStatusNote()));

        if (temporarilyClosed) {
            poi.setAvailableOnTripDate(Boolean.FALSE);
            poi.setOperatingStatus("CLOSED");
            poi.setAvailabilityNote(firstNonBlank(poi.getStatusNote(), "\u666F\u70B9\u5F53\u524D\u5904\u4E8E\u4E34\u65F6\u5173\u95ED\u72B6\u6001\u3002"));
            return;
        }

        if (closedByWeekday) {
            poi.setAvailableOnTripDate(Boolean.FALSE);
            poi.setOperatingStatus("CLOSED");
            poi.setAvailabilityNote(firstNonBlank(
                    poi.getStatusNote(),
                    "\u8BE5\u666F\u70B9\u5728" + describeWeekday(tripDate.getDayOfWeek()) + "\u4E0D\u5F00\u653E\u3002"
            ));
            return;
        }

        if (stale || missingBusinessHours) {
            poi.setOperatingStatus("CHECK_REQUIRED");
            poi.setAvailabilityNote(firstNonBlank(
                    poi.getStatusNote(),
                    missingBusinessHours
                            ? "\u8425\u4E1A\u65F6\u95F4\u4FE1\u606F\u4E0D\u5B8C\u6574\uFF0C\u8BF7\u51FA\u53D1\u524D\u518D\u6B21\u786E\u8BA4\u3002"
                            : "\u5F53\u524D\u573A\u9986\u72B6\u6001\u8D85\u8FC7 14 \u5929\u672A\u6838\u9A8C\uFF0C\u8BF7\u51FA\u53D1\u524D\u518D\u6B21\u786E\u8BA4\u3002"
            ));
        }
    }

    /**
     * 根据 updatedAt 判断当前业务条件是否成立。
     */
    private boolean isStatusStale(LocalDateTime updatedAt) {
        return updatedAt == null || updatedAt.toLocalDate().isBefore(LocalDate.now().minusDays(STALE_DAYS));
    }

    /**
     * 解析 raw，转换成后续计算需要的结构化数据。
     */
    private Set<DayOfWeek> parseClosedWeekdays(String raw) {
        if (!StringUtils.hasText(raw)) {
            return EnumSet.noneOf(DayOfWeek.class);
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> {
                    try {
                        return DayOfWeek.valueOf(value.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                })
                .filter(day -> day != null)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
    }

    /**
     * 把 DayOfWeek 转换为中文星期文案，用于闭馆提示。
     */
    private String describeWeekday(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "\u5468\u4E00";
            case TUESDAY -> "\u5468\u4E8C";
            case WEDNESDAY -> "\u5468\u4E09";
            case THURSDAY -> "\u5468\u56DB";
            case FRIDAY -> "\u5468\u4E94";
            case SATURDAY -> "\u5468\u516D";
            case SUNDAY -> "\u5468\u65E5";
        };
    }

    /**
     * 从多个配置候选值中返回第一个非空字符串，用于连接配置兜底。
     */
    private String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    /**
     * 清理文本首尾空白，空字符串转为 null，避免无效状态说明。
     */
    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /**
     * 把 poi 转换成 Controller 或前端需要的返回对象。
     */
    private PoiSearchResultVO toSearchResult(Poi poi) {
        return new PoiSearchResultVO(
                poi.getName(),
                poi.getAddress(),
                poi.getCategory(),
                poi.getLatitude(),
                poi.getLongitude(),
                poi.getCityName(),
                poi.getCityCode(),
                StringUtils.hasText(poi.getStatusSource()) ? poi.getStatusSource() : "local-db"
        );
    }
}
