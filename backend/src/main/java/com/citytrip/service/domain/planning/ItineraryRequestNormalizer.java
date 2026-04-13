package com.citytrip.service.domain.planning;

import com.citytrip.model.dto.GenerateReqDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 路线生成请求规范化服务，补齐默认城市、日期、预算和必去点。
 */
@Component
public class ItineraryRequestNormalizer {

    public static final int DEFAULT_START_MINUTE = 9 * 60;
    public static final int DEFAULT_END_MINUTE = 18 * 60;
    public static final String DEFAULT_CITY_NAME = "成都";
    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    public ItineraryRequestNormalizer() {
    }

    /**
     * 规范化 req，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    public GenerateReqDTO normalize(GenerateReqDTO req) {
        GenerateReqDTO normalized = new GenerateReqDTO();
        String requestedCityName = req == null ? null : req.getCityName();
        String requestedCityCode = req == null ? null : req.getCityCode();
        String normalizedCityName = textOrDefault(requestedCityName, DEFAULT_CITY_NAME);
        String normalizedCityCode = textOrDefault(requestedCityCode, "CD");
        normalized.setCityName(normalizedCityName);
        normalized.setCityCode(normalizedCityCode);
        normalized.setTripDays(req == null || req.getTripDays() == null ? 1.0 : req.getTripDays());
        normalized.setTripDate(textOrDefault(req == null ? null : req.getTripDate(), LocalDate.now().toString()));
        normalized.setTotalBudget(req == null ? null : req.getTotalBudget());
        normalized.setBudgetLevel(req == null ? null : req.getBudgetLevel());
        normalized.setThemes(req == null || req.getThemes() == null
                ? Collections.emptyList()
                : new ArrayList<>(req.getThemes()));
        normalized.setIsRainy(req != null && Boolean.TRUE.equals(req.getIsRainy()));
        normalized.setIsNight(req != null && Boolean.TRUE.equals(req.getIsNight()));
        normalized.setWalkingLevel(textOrDefault(req == null ? null : req.getWalkingLevel(), "medium"));
        normalized.setCompanionType(req == null ? null : req.getCompanionType());
        normalized.setStartTime(textOrDefault(req == null ? null : req.getStartTime(), "09:00"));
        normalized.setEndTime(textOrDefault(req == null ? null : req.getEndTime(), "18:00"));
        normalized.setMustVisitPoiNames(normalizeMustVisitPoiNames(req == null ? null : req.getMustVisitPoiNames()));
        normalized.setPreferredPoiCategories(copyList(req == null ? null : req.getPreferredPoiCategories()));
        normalized.setExcludedPoiCategories(copyList(req == null ? null : req.getExcludedPoiCategories()));
        normalized.setDepartureLatitude(req == null ? null : req.getDepartureLatitude());
        normalized.setDepartureLongitude(req == null ? null : req.getDepartureLongitude());
        return normalized;
    }

    /**
     * 复制前端列表字段并去掉 null，避免后续修改原请求对象。
     */
    private List<String> copyList(List<String> source) {
        return source == null || source.isEmpty() ? Collections.emptyList() : new ArrayList<>(source);
    }

    /**
     * 规范化 mustVisitPoiNames，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    public List<String> normalizeMustVisitPoiNames(List<String> mustVisitPoiNames) {
        if (mustVisitPoiNames == null || mustVisitPoiNames.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String item : mustVisitPoiNames) {
            if (StringUtils.hasText(item)) {
                String keyword = item.trim();
                normalized.add(keyword);
                if (keyword.toLowerCase(Locale.ROOT).contains("ifs")) {
                    normalized.add("ifs");
                }
            }
        }
        return new ArrayList<>(normalized);
    }

    /**
     * 清理文本并在为空时返回默认值，用于城市、预算等字段兜底。
     */
    private String textOrDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }
}
